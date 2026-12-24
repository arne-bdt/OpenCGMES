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

package de.soptim.opencgmes.cimxml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import de.soptim.opencgmes.cimxml.graph.CimProfile;
import de.soptim.opencgmes.cimxml.parser.CimXmlParser;
import de.soptim.opencgmes.cimxml.rdfs.CimProfileRegistryStd;
import de.soptim.opencgmes.cimxml.sparql.core.CimDatasetGraph;
import de.soptim.opencgmes.cimxml.sparql.core.LinkedCimDatasetGraph;
import de.soptim.opencgmes.cimxml.writer.WriterCimXmlStaxSr;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Set;
import org.apache.jena.datatypes.xsd.XSDDatatype;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.riot.system.ErrorHandlerFactory;
import org.apache.jena.sparql.graph.GraphFactory;
import org.junit.Test;

/**
 * Tests of the header of the ENTSO-E metadata specification: dcat:Dataset for full models and
 * dcatcim:DifferenceSet for difference models.
 */
public class TestDcatHeader {

  private static final String CIM = "https://cim.ucaiug.io/ns#";
  private static final Node MODEL = iri("urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a01");
  private static final Node ELEMENT = iri("urn:uuid:135c601e-bad4-4872-ba8f-b15baf91bd2f");

  private static final String FULL_MODEL = """
      <?xml version='1.0' encoding='UTF-8'?>
      <?iec61970-552 version="2.0"?>
      <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns:cim="https://cim.ucaiug.io/ns#" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:dcat="http://www.w3.org/ns/dcat#" xml:base="urn:uuid:">
        <dcat:Dataset rdf:about="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a01">
          <dcterms:conformsTo rdf:resource="http://example.org/MyProfile/1.0"/>
          <dcterms:conformsTo rdf:resource="https://cim.ucaiug.io/ns#"/>
          <dcterms:description xml:lang="en">A small model</dcterms:description>
          <dcterms:issued rdf:datatype="http://www.w3.org/2001/XMLSchema#dateTime">2026-01-01T00:00:00Z</dcterms:issued>
          <dcterms:replaces rdf:resource="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a03"/>
          <dcterms:requires rdf:resource="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a04"/>
          <dcat:previousVersion rdf:resource="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a02"/>
          <dcat:version>1.0.0</dcat:version>
        </dcat:Dataset>
        <cim:MyElement rdf:about="#_135c601e-bad4-4872-ba8f-b15baf91bd2f">
          <cim:MyElement.count>5</cim:MyElement.count>
          <cim:MyElement.other rdf:resource="#_2d1e4820-8858-49de-b441-5a03e7c40035"/>
        </cim:MyElement>
      </rdf:RDF>""";

  private static final String DIFFERENCE_MODEL = """
      <?xml version='1.0' encoding='UTF-8'?>
      <?iec61970-552 version="2.0"?>
      <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns:cim="https://cim.ucaiug.io/ns#" xmlns:dcatcim="https://cim4.eu/ns/dcatcim#" xmlns:dcat="http://www.w3.org/ns/dcat#" xml:base="urn:uuid:">
        <dcatcim:DifferenceSet rdf:about="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a01">
          <dcat:previousVersion rdf:resource="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a02"/>
          <dcatcim:forwardDifferences rdf:parseType="Statements">
            <rdf:Description rdf:about="#_135c601e-bad4-4872-ba8f-b15baf91bd2f">
              <cim:MyElement.count>6</cim:MyElement.count>
            </rdf:Description>
          </dcatcim:forwardDifferences>
          <dcatcim:reverseDifferences rdf:parseType="Statements">
            <rdf:Description rdf:about="#_135c601e-bad4-4872-ba8f-b15baf91bd2f">
              <cim:MyElement.count>5</cim:MyElement.count>
            </rdf:Description>
          </dcatcim:reverseDifferences>
        </dcatcim:DifferenceSet>
      </rdf:RDF>""";

  @Test
  public void readFullModel() {
    var dataset = parse(FULL_MODEL);

    assertTrue(dataset.isFullModel());
    assertFalse(dataset.isDifferenceModel());
    assertEquals(3, dataset.getBody().size());
    assertEquals(12, dataset.fullModelToSingleGraph().size());

    var header = dataset.getModelHeader();
    assertEquals(9, header.size());
    assertTrue(header.isDcatHeader());
    assertTrue(header.isFullModel());
    assertFalse(header.isDifferenceModel());
    assertEquals(MODEL, header.getModel());
    assertEquals(Set.of(iri("http://example.org/MyProfile/1.0"), iri(CIM)), header.getProfiles());
    assertEquals(Set.of(
            iri("urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a02"),
            iri("urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a03")),
        header.getSupersedes());
    assertEquals(Set.of(iri("urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a04")),
        header.getDependentOn());
  }

  @Test
  public void readDifferenceModel() {
    var dataset = parse(DIFFERENCE_MODEL);

    assertTrue(dataset.isDifferenceModel());
    assertFalse(dataset.isFullModel());
    assertTrue(dataset.getForwardDifferences().contains(ELEMENT, count(), literal("6")));
    assertTrue(dataset.getReverseDifferences().contains(ELEMENT, count(), literal("5")));
    assertEquals(1, dataset.getForwardDifferences().size());
    assertEquals(1, dataset.getReverseDifferences().size());
    assertNull(dataset.getPreconditions());

    var header = dataset.getModelHeader();
    assertEquals(2, header.size());
    assertTrue(header.isDcatHeader());
    assertTrue(header.isDifferenceModel());
    assertFalse(header.isFullModel());
    assertEquals(MODEL, header.getModel());
    assertEquals(Set.of(iri("urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a02")),
        header.getSupersedes());
  }

  @Test
  public void writeFullModel() {
    assertEquals(FULL_MODEL, write(parse(FULL_MODEL)));
  }

  @Test
  public void writeDifferenceModel() {
    assertEquals(DIFFERENCE_MODEL, write(parse(DIFFERENCE_MODEL)));
  }

  @Test
  public void writeDeclaresTheNamespaceOfTheHeader() {
    var header = GraphFactory.createGraphMem();
    header.getPrefixMapping().setNsPrefix("cim", CIM);
    header.add(MODEL, iri("http://www.w3.org/1999/02/22-rdf-syntax-ns#type"),
        CimHeaderVocabulary.TYPE_DATASET);
    var dataset = new LinkedCimDatasetGraph(GraphFactory.createGraphMem());
    dataset.addGraph(CimHeaderVocabulary.TYPE_FULL_MODEL, header);
    dataset.prefixes().add("rdf", "http://www.w3.org/1999/02/22-rdf-syntax-ns#");
    dataset.prefixes().add("cim", CIM);

    var result = parse(write(dataset));

    assertTrue(result.getModelHeader().isDcatHeader());
    assertEquals(MODEL, result.getModelHeader().getModel());
  }

  @Test
  public void headerPropertiesAfterTheDifferencesBelongToTheHeader() {
    var dataset = parse(DIFFERENCE_MODEL.replace("</dcatcim:DifferenceSet>",
        "<dcat:version>1.1.0</dcat:version></dcatcim:DifferenceSet>"));

    var version = iri(CimHeaderVocabulary.NS_DCAT + "version");
    assertTrue(dataset.getModelHeader().contains(MODEL, version, literal("1.1.0")));
    assertFalse(dataset.getReverseDifferences().contains(MODEL, version, Node.ANY));
  }

  @Test
  public void datasetInTheContentIsNotTheHeader() {
    var dataset = parse(rdf("""
        <cim:MyElement rdf:about="#_135c601e-bad4-4872-ba8f-b15baf91bd2f"/>
        <dcat:Dataset rdf:about="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a01"/>
        """));

    assertFalse(dataset.isFullModel());
    assertEquals(2, dataset.getDefaultGraph().size());
  }

  @Test
  public void datasetInTheContentOfFullModelBelongsToTheBody() {
    var dataset = parse(rdf("""
        <md:FullModel rdf:about="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a05"/>
        <dcat:Dataset rdf:about="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a01"/>
        """));

    assertFalse(dataset.getModelHeader().isDcatHeader());
    assertEquals(iri("urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a05"),
        dataset.getModelHeader().getModel());
    assertEquals(1, dataset.getBody().size());
  }

  @Test
  public void nestedDatasetIsNotTheModel() {
    var dataset = parse(rdf("""
        <dcat:Dataset rdf:about="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a01">
          <dcterms:hasPart>
            <dcat:Dataset rdf:about="urn:uuid:0e3a2f4c-5a0b-4f0e-9d6b-1f6f0f1f2a05"/>
          </dcterms:hasPart>
        </dcat:Dataset>
        """));

    assertEquals(MODEL, dataset.getModelHeader().getModel());
  }

  @Test
  public void datatypesComeFromTheRegisteredProfile() {
    var parser = new CimXmlParser(ErrorHandlerFactory.errorHandlerNoWarnings);
    parser.getCimProfileRegistry().register(CimProfile.wrap(parse(PROFILE).getDefaultGraph()));

    var body = parser.parseCimModel(new StringReader(FULL_MODEL)).getBody();

    assertTrue(body.contains(ELEMENT, count(),
        NodeFactory.createLiteralDT("5", XSDDatatype.XSDinteger)));
  }

  @Test
  public void writeUsesTheTypesOfTheRegisteredProfile() {
    var registry = new CimProfileRegistryStd();
    registry.register(CimProfile.wrap(parse(PROFILE).getDefaultGraph()));
    var stringWriter = new StringWriter();

    new WriterCimXmlStaxSr().write(stringWriter, parse(FULL_MODEL), null, true, registry);

    assertTrue(stringWriter.toString().contains(
        "<cim:MyElement rdf:ID=\"_135c601e-bad4-4872-ba8f-b15baf91bd2f\">"));
  }

  private static final String PROFILE = """
      <?xml version="1.0" encoding="UTF-8"?>
      <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns:rdfs="http://www.w3.org/2000/01/rdf-schema#" xmlns:cims="http://iec.ch/TC57/1999/rdf-schema-extensions-19990926#" xmlns:owl="http://www.w3.org/2002/07/owl#" xmlns:dcat="http://www.w3.org/ns/dcat#" xmlns:cim="https://cim.ucaiug.io/ns#" xml:base="https://cim.ucaiug.io/ns">
        <owl:Ontology rdf:about="http://example.org/MyProfile#Ontology">
          <dcat:keyword>MY</dcat:keyword>
          <owl:versionIRI rdf:resource="http://example.org/MyProfile/1.0"/>
        </owl:Ontology>
        <rdfs:Class rdf:about="#MyElement"/>
        <rdfs:Class rdf:about="#Integer">
          <rdfs:label>Integer</rdfs:label>
          <cims:stereotype>Primitive</cims:stereotype>
        </rdfs:Class>
        <rdf:Property rdf:about="#MyElement.count">
          <rdfs:domain rdf:resource="#MyElement"/>
          <cims:dataType rdf:resource="#Integer"/>
        </rdf:Property>
      </rdf:RDF>
      """;

  private static String rdf(String content) {
    return """
        <?xml version="1.0" encoding="UTF-8"?>
        <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns:cim="https://cim.ucaiug.io/ns#" xmlns:md="http://iec.ch/TC57/61970-552/ModelDescription/1#" xmlns:dcat="http://www.w3.org/ns/dcat#" xmlns:dcterms="http://purl.org/dc/terms/">
        %s
        </rdf:RDF>
        """.formatted(content);
  }

  private static CimDatasetGraph parse(String cimxml) {
    return new CimXmlParser(ErrorHandlerFactory.errorHandlerNoWarnings)
        .parseCimModel(new StringReader(cimxml));
  }

  private static String write(CimDatasetGraph dataset) {
    var stringWriter = new StringWriter();
    new WriterCimXmlStaxSr().write(stringWriter, dataset, null, true);
    return stringWriter.toString();
  }

  private static Node count() {
    return iri(CIM + "MyElement.count");
  }

  private static Node iri(String iri) {
    return NodeFactory.createURI(iri);
  }

  private static Node literal(String text) {
    return NodeFactory.createLiteralString(text);
  }
}
