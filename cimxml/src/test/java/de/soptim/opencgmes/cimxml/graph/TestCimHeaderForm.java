/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package de.soptim.opencgmes.cimxml.graph;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
import org.apache.jena.datatypes.xsd.XSDDatatype;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;
import org.apache.jena.sparql.graph.GraphFactory;
import org.junit.Test;

public class TestCimHeaderForm {

  private static final String PREFIXES = """
      PREFIX cim: <http://iec.ch/TC57/CIM100#>
      PREFIX md: <http://iec.ch/TC57/61970-552/ModelDescription/1#>
      PREFIX dm: <http://iec.ch/TC57/61970-552/DifferenceModel/1#>
      PREFIX dcat: <http://www.w3.org/ns/dcat#>
      PREFIX dcatcim: <https://cim4.eu/ns/dcatcim#>
      PREFIX dcterms: <http://purl.org/dc/terms/>
      PREFIX owl: <http://www.w3.org/2002/07/owl#>
      PREFIX : <urn:uuid:>
      """;
  private static final Node OLD = NodeFactory.createURI("urn:uuid:old");
  private static final Node NEW = NodeFactory.createURI("urn:uuid:new");

  private static Graph graph(String turtle) {
    var graph = GraphFactory.createDefaultGraph();
    RDFParser.fromString(PREFIXES + turtle, Lang.TURTLE).parse(graph);
    return graph;
  }

  @Test
  public void findsTheForm() {
    var full = graph(":old a md:FullModel ; md:Model.version '1' .");
    var dataset = graph(":old a dcat:Dataset .");
    assertEquals(Optional.of(CimHeaderForm.FULL_MODEL), CimHeaderForm.of(full));
    assertEquals(Optional.of(CimHeaderForm.DATASET), CimHeaderForm.of(dataset, OLD));
    assertEquals(Optional.of(OLD), CimHeaderForm.DATASET.fullModel(dataset));
    assertTrue(CimHeaderForm.of(dataset, NEW).isEmpty());
    assertTrue(CimHeaderForm.of(graph(":old a dm:DifferenceModel .")).isEmpty());
    assertTrue(CimHeaderForm.of(graph("[] a dcat:Dataset .")).isEmpty());
  }

  @Test
  public void separatesThePropertiesOfOneVersion() {
    for (var form : CimHeaderForm.values()) {
      assertTrue(form.isOnlyForOneVersion(form.created()));
      assertTrue(form.isOnlyForOneVersion(form.previous()));
      assertFalse(form.isOnlyForOneVersion(form.identity()));
      assertFalse(form.isOnlyForOneVersion(form.start()));
    }
    assertNull(CimHeaderForm.FULL_MODEL.end());
    assertTrue(CimHeaderForm.DATASET.isOnlyForOneVersion(CimHeaderForm.PREDICATE_IDENTIFIER));
  }

  @Test
  public void addsDatatypesOnlyToValidStrings() {
    var start = CimHeaderForm.DATASET.start();
    var valid = Triple.create(OLD, start, NodeFactory.createLiteralString("2026-01-01T00:00:00Z"));
    var invalid = Triple.create(OLD, start, NodeFactory.createLiteralString("tomorrow"));
    var reference = Triple.create(OLD, start, NEW);
    assertEquals(XSDDatatype.XSDdateTimeStamp,
        CimHeaderForm.withDatatype(valid).getObject().getLiteralDatatype());
    assertSame(invalid, CimHeaderForm.withDatatype(invalid));
    assertSame(reference, CimHeaderForm.withDatatype(reference));
    assertSame(valid, CimHeaderForm.withDatatype(valid, null));
  }

  @Test
  public void createsTheHeaderOfADifferenceModel() {
    var header = graph(":new a md:FullModel ; md:Model.version '2' ; md:Model.Supersedes :older .");
    var expected = graph(
        ":new a dm:DifferenceModel ; md:Model.version '2' ; md:Model.Supersedes :old .");
    assertTrue(expected.isIsomorphicWith(
        CimHeaderForm.FULL_MODEL.toDifferenceHeader(header, NEW, OLD)));
    // The input does not change.
    assertEquals(3, header.size());
  }

  @Test
  public void createsTheHeaderOfTheNewFullModel() {
    var superseded = graph(":old a md:FullModel ; md:Model.version '1' ; md:Model.profile 'p' ;"
        + " md:Model.scenarioTime '2026-01-01T00:00:00Z' ; md:Model.DependentOn :eq .");
    var difference = CimModelHeader.wrap(graph(":new a dm:DifferenceModel ; md:Model.version '2' ;"
        + " md:Model.Supersedes :old ; md:Model.DependentOn :eq2 ; dm:forwardDifferences [] ."));
    var expected = graph(":new a md:FullModel ; md:Model.version '2' ; md:Model.Supersedes :old ;"
        + " md:Model.profile 'p' ; md:Model.scenarioTime '2026-01-01T00:00:00Z' ;"
        + " md:Model.DependentOn :eq2 .");
    assertTrue(expected.isIsomorphicWith(CimHeaderForm.toFullHeader(difference, OLD, superseded)));
  }

  @Test
  public void createsTheHeaderOfTheNewDataset() {
    var superseded = graph(":old a dcat:Dataset ; dcat:keyword 'CO' ; dcterms:publisher :tso .");
    var difference = CimModelHeader.wrap(
        graph(":new a dcatcim:DifferenceSet ; dcat:previousVersion :old ."));
    var expected = graph(":new a dcat:Dataset ; dcat:previousVersion :old ; dcat:keyword 'CO' ;"
        + " dcterms:publisher :tso .");
    assertTrue(expected.isIsomorphicWith(CimHeaderForm.toFullHeader(difference, OLD, superseded)));
  }

  @Test
  public void findsTheNamespaceWithoutPrefixes() {
    var graph = GraphFactory.createDefaultGraph();
    graph("cim:ACLineSegment cim:a cim:b . :x cim:c 'y' .").find().forEachRemaining(graph::add);
    assertNull(CimGraph.getCimNs(graph));
    assertEquals("http://iec.ch/TC57/CIM100#", CimGraph.findCimNs(graph));
    assertNull(CimGraph.findCimNs(graph(":x md:a 'y' .")));
  }

  @Test
  public void findsTheProfileOfAReference() {
    var profile = CimProfile.wrap(graph("<http://example.org/ontology> a owl:Ontology ;"
        + " owl:versionIRI <https://ap-voc.cim4.eu/Contingency/2.3> ; dcat:keyword 'CO' ."));
    assertTrue(profile.isMeantBy("https://ap-voc.cim4.eu/Contingency/2.3"));
    assertTrue(profile.isMeantBy("https://ap.cim4.eu/Contingency-EU/2.3"));
    assertFalse(profile.isMeantBy("https://ap.cim4.eu/Contingency/2.4"));
    assertFalse(profile.isMeantBy("2.3"));
  }
}
