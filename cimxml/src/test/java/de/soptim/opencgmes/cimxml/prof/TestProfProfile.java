/*
 *    Copyright (c) 2026 SOPTIM AG
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 *
 *    SPDX-License-Identifier: Apache-2.0
 */

package de.soptim.opencgmes.cimxml.prof;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;
import org.apache.jena.sparql.graph.GraphFactory;
import org.junit.Test;

public class TestProfProfile {

  /** The same form as the files of ENTSO-E, with the base in the namespace of W3C. */
  private static final String PUBLISHED = """
      <rdf:RDF xml:base="http://www.w3.org/ns/dx/prof"
          xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
          xmlns:owl="http://www.w3.org/2002/07/owl#"
          xmlns:dcterms="http://purl.org/dc/terms/"
          xmlns:dcat="http://www.w3.org/ns/dcat#"
          xmlns:prof="http://www.w3.org/ns/dx/prof/">
        <prof:Profile rdf:about="http://example.org/State#Ontology">
          <owl:versionIRI rdf:resource="http://example.org/State/1.0"/>
          <dcat:keyword>ST</dcat:keyword>
          <dcterms:title xml:lang="en">State</dcterms:title>
          <dcterms:creator rdf:parseType="Resource">
            <dcterms:title>Nobody</dcterms:title>
          </dcterms:creator>
          <prof:isProfileOf rdf:resource="http://example.org/Equipment#Ontology"/>
          <prof:hasResource>
            <prof:ResourceDescriptor rdf:about="http://example.org/State/1.0/vocabulary">
              <prof:hasRole rdf:resource="http://www.w3.org/ns/dx/prof/role/vocabulary"/>
              <prof:hasArtifact rdf:resource="State.rdf"/>
            </prof:ResourceDescriptor>
          </prof:hasResource>
          <prof:hasResource>
            <prof:ResourceDescriptor rdf:about="http://example.org/State/constraints/1.0">
              <prof:hasRole rdf:resource="http://www.w3.org/ns/dx/prof/role/Constraints"/>
              <prof:hasArtifact>files/State-SHACL.ttl</prof:hasArtifact>
            </prof:ResourceDescriptor>
          </prof:hasResource>
        </prof:Profile>
        <prof:Profile rdf:about="http://example.org/Other#Ontology">
          <prof:hasToken>OT</prof:hasToken>
        </prof:Profile>
      </rdf:RDF>
      """;

  private static Graph parse(String text, Lang lang) {
    var graph = GraphFactory.createDefaultGraph();
    RDFParser.source(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)))
        .lang(lang).parse(graph);
    return graph;
  }

  @Test
  public void readsThePublishedForm() {
    var profiles = ProfProfile.read(parse(PUBLISHED, Lang.RDFXML));

    assertEquals(List.of("OT", "ST"), profiles.stream().map(ProfProfile::token).toList());
    var state = profiles.get(1);
    assertEquals("http://example.org/State#Ontology", state.iri());
    assertEquals("http://example.org/State/1.0", state.versionIri());
    assertEquals(List.of("http://example.org/Equipment#Ontology"), state.dependencies());
    assertEquals(List.of(
        new ProfResource("http://example.org/State/1.0/vocabulary", ProfRole.VOCABULARY,
            "State.rdf", null),
        new ProfResource("http://example.org/State/constraints/1.0", ProfRole.CONSTRAINTS,
            "State-SHACL.ttl", null)), state.resources());
  }

  @Test
  public void keepsAllStatementsOfOneProfile() {
    var source = parse(PUBLISHED, Lang.RDFXML);
    var profiles = ProfProfile.read(source);

    // Also the statements about the blank node of the creator.
    assertEquals(source.size(),
        profiles.stream().mapToInt(profile -> profile.graph().size()).sum());
    assertNull(profiles.get(0).versionIri());
  }

  @Test
  public void findsNoProfileInAnotherFile() {
    assertTrue(ProfProfile.read(GraphFactory.createDefaultGraph()).isEmpty());
  }

  @Test
  public void rejectsAProfileWithoutToken() {
    var graph = parse("<urn:x> a <http://www.w3.org/ns/dx/prof/Profile> .", Lang.TURTLE);
    var error = assertThrows(IllegalArgumentException.class, () -> ProfProfile.read(graph));
    assertTrue(error.getMessage().contains("urn:x"));
  }

  @Test
  public void findsTheRoles() {
    assertEquals(ProfRole.VALIDATION, ProfRole.of(ProfRole.VALIDATION.iri()));
    assertEquals(ProfRole.OTHER, ProfRole.of("http://example.org/guidance"));
    assertEquals(ProfRole.OTHER, ProfRole.of(null));
  }

  @Test
  public void readsItsOwnFileAgain() {
    var schema = parse("""
        PREFIX dcterms: <http://purl.org/dc/terms/>
        PREFIX owl: <http://www.w3.org/2002/07/owl#>
        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
        <http://example.org/State#Ontology> a owl:Ontology ; dcterms:title "State"@en ;
          owl:versionIRI <http://example.org/State/1.0> ; rdfs:comment "not copied" ;
          dcterms:creator [ dcterms:title "not copied" ] .
        <http://example.org/State#A> a rdfs:Class .
        """, Lang.TURTLE);
    var resources = List.of(
        new ProfResource("http://example.org/State/1.0/vocabulary", ProfRole.VOCABULARY,
            "State.rdf", null),
        new ProfResource("http://example.org/State/validation/1.0", ProfRole.VALIDATION, null,
            "Rules"));
    var made = ProfProfile.create("ST", "http://example.org/State#Ontology",
        "http://example.org/State/1.0", schema, List.of("http://example.org/Equipment#Ontology"),
        resources, "A test made this.");

    var out = new ByteArrayOutputStream();
    made.write(out);
    var again = ProfProfile.read(parse(out.toString(StandardCharsets.UTF_8), Lang.RDFXML));

    assertEquals(1, again.size());
    var profile = again.get(0);
    assertEquals(made.token(), profile.token());
    assertEquals(made.iri(), profile.iri());
    assertEquals(made.versionIri(), profile.versionIri());
    assertEquals(made.dependencies(), profile.dependencies());
    assertEquals(made.resources(), profile.resources());
    var subject = NodeFactory.createURI(made.iri());
    assertTrue(profile.graph().contains(subject,
        NodeFactory.createURI("http://purl.org/dc/terms/title"),
        NodeFactory.createLiteralLang("State", "en")));
    assertTrue(profile.graph().contains(subject,
        NodeFactory.createURI("http://purl.org/dc/terms/provenance"),
        NodeFactory.createLiteralString("A test made this.")));
    assertFalse(made.graph().contains(Node.ANY, Node.ANY,
        NodeFactory.createLiteralString("not copied")));
  }
}
