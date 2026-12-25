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

package de.soptim.opencgmes.cimvocabcheck.core.prof;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import de.soptim.opencgmes.cimvocabcheck.core.SparqlValidationApi;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ProfDependency.Kind;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ProfFinding.Code;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ValidationPlan.Reason;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ValidationPlan.Run;
import de.soptim.opencgmes.cimvocabcheck.core.schema.RdfsSchemaIndex;
import de.soptim.opencgmes.cimxml.graph.CimProfile;
import de.soptim.opencgmes.cimxml.prof.ProfProfile;
import de.soptim.opencgmes.cimxml.prof.ProfResource;
import de.soptim.opencgmes.cimxml.prof.ProfRole;
import de.soptim.opencgmes.cimxml.rdfs.CimProfileRegistryStd;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.apache.jena.graph.Graph;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;
import org.apache.jena.sparql.graph.GraphFactory;
import org.apache.jena.vocabulary.RDFS;
import org.junit.Test;

/** Uses four small profiles with the same structure as EQ, SSH, GL and EQBD of CGMES. */
public class ProfCatalogTest {

  private static final String PREFIXES =
      """
      PREFIX cim: <http://iec.ch/TC57/CIM100#>
      PREFIX dcat: <http://www.w3.org/ns/dcat#>
      PREFIX md: <http://iec.ch/TC57/61970-552/ModelDescription/1#>
      PREFIX owl: <http://www.w3.org/2002/07/owl#>
      PREFIX rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#>
      PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
      PREFIX sh: <http://www.w3.org/ns/shacl#>
      """;

  private static final String EQ =
      """
      cim:Equipment a rdfs:Class .
      cim:Switch a rdfs:Class ; rdfs:subClassOf cim:Equipment .
      cim:Breaker a rdfs:Class ; rdfs:subClassOf cim:Switch .
      cim:Line a rdfs:Class ; rdfs:subClassOf cim:Equipment .
      cim:Name a rdf:Property . cim:Line.length a rdf:Property .
      cim:Switch.normalOpen a rdf:Property .
      """;
  private static final String SSH =
      "cim:Switch a rdfs:Class . cim:Name a rdf:Property . cim:Switch.open a rdf:Property .";
  private static final String GL =
      "cim:Location a rdfs:Class . cim:Name a rdf:Property . cim:Location.Equipment a rdf:Property"
          + " .";

  private static final String SWITCH_RULES =
      "[] sh:targetClass cim:Switch ; sh:property [ sh:path cim:Switch.open ; sh:minCount 1 ] .";
  private static final String LOCATION_RULES =
      """
      [] sh:targetClass cim:Location ; sh:sparql [ sh:select \"""
        PREFIX cim: <http://iec.ch/TC57/CIM100#>
        SELECT $this WHERE { $this cim:Location.Equipment ?line . ?line cim:Line.length ?length }
        \""" ] .
      """;

  private static String iri(String name) {
    return "http://example.org/" + name;
  }

  private static Graph parse(String turtle) {
    var graph = GraphFactory.createDefaultGraph();
    RDFParser.fromString(PREFIXES + turtle, Lang.TURTLE).parse(graph);
    return graph;
  }

  private static CimProfile schema(String token, String content) {
    return CimProfile.wrap(
        parse(
            "<%s#Ontology> a owl:Ontology ; owl:versionIRI <%s/1.0> ; dcat:keyword \"%s\" .%n%s"
                .formatted(iri(token), iri(token), token, content)));
  }

  private static ShapesGraph shapes(String name, String content) {
    return new ShapesGraph("urn:shapes:" + name, name, name + "-SHACL.ttl", parse(content));
  }

  /** The IRI of the shapes contains the name of the profile, as in the files of ENTSO-E. */
  private static ShapesGraph shapesOf(String token, String name, String content) {
    return shapes(
        name,
        "<%s/%s/1.0#Ontology> a owl:Ontology ; owl:versionIRI <%s/%s/1.0> .%n%s"
            .formatted(iri(token), name, iri(token), name, content));
  }

  private static ProfCatalog catalog(List<ProfProfile> descriptions, List<ShapesGraph> shapes) {
    var schemas = new TreeMap<String, CimProfile>();
    schemas.put("EQ", schema("EQ", EQ));
    schemas.put("SSH", schema("SSH", SSH));
    schemas.put("GL", schema("GL", GL));
    var registry = new CimProfileRegistryStd();
    schemas.values().forEach(registry::register);
    return new ProfCatalog(
        new SparqlValidationApi(RdfsSchemaIndex.fromCimRegistry(registry)),
        schemas,
        descriptions,
        shapes);
  }

  private static ProfProfile description(
      String token, String version, List<String> needs, ProfResource... resources) {
    return ProfProfile.create(
        token,
        iri(token) + "#Ontology",
        iri(token) + "/" + version,
        GraphFactory.createDefaultGraph(),
        needs.stream().map(need -> iri(need) + "#Ontology").toList(),
        List.of(resources),
        null);
  }

  private static ShapesInfo only(ProfCatalog catalog) {
    assertEquals(1, catalog.shapes().size());
    return catalog.shapes().iterator().next();
  }

  private static ProfileInfo profile(ProfCatalog catalog, String token) {
    return catalog.profiles().stream()
        .filter(item -> item.token().equals(token))
        .findFirst()
        .orElseThrow();
  }

  private static List<Code> codes(ProfileInfo profile) {
    return profile.findings().stream().map(ProfFinding::code).toList();
  }

  // Analysis

  @Test
  public void shapesBelongToTheOnlySchemaWithAllTerms() {
    var info = only(catalog(List.of(), List.of(shapes("Switch", SWITCH_RULES))));

    assertEquals(List.of("SSH"), info.profiles());
    assertFalse(info.listed());
  }

  @Test
  public void aDifferentSchemaSuppliesTheSubclasses() {
    var catalog = catalog(List.of(), List.of(shapes("Switch", SWITCH_RULES)));

    // Only the schema of EQ is necessary, not its data.
    assertEquals(ProfRole.CONSTRAINTS, only(catalog).role());
    assertEquals(List.of("EQ"), profile(catalog, "SSH").needs());
    assertEquals(List.of(iri("EQ#Ontology")), catalog.derive("SSH", null).dependencies());
    var data =
        new InstanceGraphs(
            Map.of("EQ", Set.of("eq"), "SSH", Set.of("ssh")), Set.of(), Set.of(), false);
    var run = catalog.plan(data, item -> true).runs().get(0);
    assertEquals(List.of("ssh"), run.graphs());
    assertEquals(List.of("EQ", "SSH"), run.schemas());
  }

  @Test
  public void embeddedSparqlIsEvidenceForADependency() {
    var info = only(catalog(List.of(), List.of(shapesOf("GL", "Location", LOCATION_RULES))));

    assertEquals(List.of("GL"), info.profiles());
    assertEquals(
        List.of(
            new ProfDependency(
                "EQ", Kind.VOCABULARY, List.of("http://iec.ch/TC57/CIM100#Line.length"))),
        info.dependencies());
    assertEquals(ProfRole.VALIDATION, info.role());
  }

  @Test
  public void termsOfMostProfilesBelongToAllData() {
    var info =
        only(
            catalog(
                List.of(),
                List.of(shapes("Name", "[] sh:targetSubjectsOf cim:Name ; sh:nodeKind sh:IRI ."))));

    assertTrue(info.profiles().isEmpty());
  }

  @Test
  public void theIriSelectsOneOfTwoProfiles() {
    var content = "[] sh:targetClass cim:Switch ; sh:nodeKind sh:IRI .";
    assertEquals(
        List.of("EQ", "SSH"),
        only(catalog(List.of(), List.of(shapes("Switch", content)))).profiles());
    assertEquals(
        List.of("EQ"),
        only(catalog(List.of(), List.of(shapesOf("EQ", "Switch", content)))).profiles());
  }

  @Test
  public void reportsUnknownTermsAndHeaders() {
    var info =
        only(
            catalog(
                List.of(),
                List.of(
                    shapes(
                        "Switch",
                        SWITCH_RULES
                            + "[] sh:targetClass cim:Swich ; sh:property [ sh:path md:Model.version"
                            + " ] ."))));

    assertEquals(List.of("http://iec.ch/TC57/CIM100#Swich"), info.unknownTerms());
    assertTrue(info.usesHeader());
  }

  // Descriptions

  @Test
  public void aDescriptionHasPriority() {
    var item = shapes("Switch", SWITCH_RULES);
    var resource = new ProfResource("urn:other", ProfRole.VALIDATION, "Switch-SHACL.ttl", null);
    var catalog =
        catalog(List.of(description("GL", "1.0", List.of("SSH"), resource)), List.of(item));

    assertEquals(List.of("GL"), only(catalog).profiles());
    assertEquals(ProfRole.VALIDATION, only(catalog).role());
    assertTrue(only(catalog).listed());
    assertTrue(catalog.description("GL").isPresent());
    assertTrue(catalog.description("EQ").isEmpty());
  }

  @Test
  public void theClosureCanContainACycle() {
    var catalog =
        catalog(
            List.of(
                description("EQ", "1.0", List.of("SSH")),
                description("SSH", "1.0", List.of("EQ")),
                description("GL", "1.0", List.of("EQ"))),
            List.of());

    assertEquals(Set.of("EQ", "SSH", "GL"), catalog.closure(List.of("GL")));
    assertEquals(Set.of("EQ", "SSH"), catalog.closure(List.of("EQ")));
    assertEquals(List.of(Code.DEPENDENCY_CYCLE), codes(profile(catalog, "EQ")));
  }

  @Test
  public void findsTheProblemsOfADescription() {
    var resource = new ProfResource("urn:missing", ProfRole.CONSTRAINTS, null, null);
    var foreign = new ProfResource(iri("SSH/Switch/1.0"), ProfRole.CONSTRAINTS, null, null);
    var catalog =
        catalog(
            List.of(description("GL", "2.0", List.of("SSH", "XX"), resource, foreign)),
            List.of(
                shapesOf("GL", "Location", LOCATION_RULES),
                shapesOf("SSH", "Switch", SWITCH_RULES)));

    // The analysis finds the profile of the shapes "Location", because no description names them.
    var profile = profile(catalog, "GL");
    assertEquals(
        List.of(
            Code.VERSION_MISMATCH,
            Code.SHAPES_NOT_FOUND,
            Code.PROFILE_NOT_FOUND,
            Code.MISSING_DEPENDENCY,
            Code.MISSING_HIERARCHY),
        codes(profile).stream()
            .filter(code -> code.severity() != ProfFinding.Severity.INFO)
            .toList());
    assertEquals("PROF-001", Code.VERSION_MISMATCH.id());
  }

  @Test
  public void reportsWhatADescriptionContainsWithoutNeed() {
    var foreign = new ProfResource(iri("SSH/Switch/1.0"), ProfRole.CONSTRAINTS, null, null);
    var catalog =
        catalog(
            List.of(
                description("GL", "1.0", List.of("EQ", "SSH"), foreign),
                description("SSH", "1.0", List.of("EQ"), foreign)),
            List.of(
                shapesOf("GL", "Location", LOCATION_RULES),
                shapesOf("SSH", "Switch", SWITCH_RULES)));

    // Two descriptions contain the shapes "Switch". Their IRI tells that they belong to SSH.
    assertEquals(
        List.of(Code.SHAPES_OF_OTHER_PROFILE, Code.DEPENDENCY_WITHOUT_EVIDENCE),
        codes(profile(catalog, "GL")));
  }

  @Test
  public void aDerivedDescriptionHasNoFindings() {
    var items =
        List.of(
            shapesOf("GL", "Location", LOCATION_RULES),
            shapes("Name", "[] sh:targetSubjectsOf cim:Name ; sh:nodeKind sh:IRI ."));
    var derived = catalog(List.of(), items).derive("GL", "A test made this.");

    assertEquals(iri("GL#Ontology"), derived.iri());
    assertEquals(iri("GL/1.0"), derived.versionIri());
    assertEquals(List.of(iri("EQ#Ontology")), derived.dependencies());
    assertEquals(
        List.of(iri("GL/1.0/vocabulary"), iri("GL/Location/1.0"), "urn:shapes:Name"),
        derived.resources().stream().map(ProfResource::iri).toList());

    var catalog = catalog(ProfProfile.read(derived.graph()), items);
    assertTrue(profile(catalog, "GL").described());
    assertEquals(List.of("EQ"), profile(catalog, "GL").needs());
    assertEquals(List.of(), profile(catalog, "GL").findings());
  }

  @Test
  public void cannotDeriveWithoutASchema() {
    var catalog = catalog(List.of(), List.of());
    assertThrows(IllegalArgumentException.class, () -> catalog.derive("XX", null));
  }

  // Plan

  private static final InstanceGraphs DATA =
      new InstanceGraphs(
          Map.of("EQ", Set.of("eq"), "GL", Set.of("gl")), Set.of("header"), Set.of("bd"), false);

  private static List<String> graphs(ValidationPlan plan) {
    return plan.runs().stream().map(Run::graphs).findFirst().orElseThrow();
  }

  @Test
  public void selectsTheNecessaryDataAndSchemas() {
    var catalog = catalog(List.of(), List.of(shapesOf("GL", "Location", LOCATION_RULES)));
    var plan = catalog.plan(DATA, item -> true);

    assertEquals(List.of("bd", "eq", "gl"), graphs(plan));
    assertEquals(List.of("EQ", "GL"), plan.runs().get(0).schemas());
    assertEquals(List.of(), plan.runs().get(0).missing());
    assertTrue(catalog.plan(DATA, item -> false).runs().isEmpty());
  }

  @Test
  public void namesTheNecessaryProfilesWithoutData() {
    var catalog = catalog(List.of(), List.of(shapesOf("GL", "Location", LOCATION_RULES)));
    var data = new InstanceGraphs(Map.of("GL", Set.of("gl")), Set.of(), Set.of(), false);

    assertEquals(List.of("EQ"), catalog.plan(data, item -> true).runs().get(0).missing());
  }

  @Test
  public void shapesForAllDataGetAllGraphs() {
    var name = shapes("Name", "[] sh:targetSubjectsOf cim:Name ; sh:nodeKind sh:IRI .");
    var plan = catalog(List.of(), List.of(name)).plan(DATA, item -> true);

    assertEquals(List.of("bd", "eq", "gl", "header"), graphs(plan));
  }

  @Test
  public void skipsShapesThatDoNotApply() {
    var items = new ArrayList<ShapesGraph>();
    items.add(shapes("Switch", SWITCH_RULES));
    items.add(shapesOf("GL", "A-SolvedMAS", LOCATION_RULES));
    items.add(shapesOf("GL", "B-NotSolvedMAS", LOCATION_RULES));
    var catalog = catalog(List.of(), items);

    var plan = catalog.plan(DATA, item -> true);
    assertEquals(
        Map.of("Switch", Reason.NO_DATA, "A-SolvedMAS", Reason.DATA_IS_NOT_SOLVED), reasons(plan));
    assertEquals(
        List.of("B-NotSolvedMAS"), plan.runs().stream().map(run -> run.shapes().name()).toList());
    var solved = new InstanceGraphs(DATA.byProfile(), DATA.headers(), DATA.shared(), true);
    assertEquals(
        Reason.DATA_IS_SOLVED, reasons(catalog.plan(solved, item -> true)).get("B-NotSolvedMAS"));
  }

  private static Map<String, Reason> reasons(ValidationPlan plan) {
    var result = new TreeMap<String, Reason>();
    plan.skipped().forEach(item -> result.put(item.shapes().name(), item.reason()));
    return result;
  }

  @Test
  public void suppliesOnlyTheSubclassStatements() {
    var statements = catalog(List.of(), List.of()).subclassStatements(List.of("EQ", "XX"));

    assertEquals(3, statements.size());
    assertTrue(
        statements.stream().allMatch(t -> t.getPredicate().equals(RDFS.subClassOf.asNode())));
  }
}
