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

import de.soptim.opencgmes.cimxml.CimHeaderVocabulary;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.jena.datatypes.RDFDatatype;
import org.apache.jena.datatypes.xsd.XSDDatatype;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.sparql.graph.GraphFactory;
import org.apache.jena.vocabulary.RDF;

/**
 * The two forms of a model header. They state the same facts with different terms.
 *
 * <p>Use this type to create or change headers without a case distinction for each property. To
 * read the header of a document, {@link CimModelHeader} is usually sufficient.
 */
public enum CimHeaderForm {

  /** The header md:FullModel or dm:DifferenceModel of IEC 61970-552. */
  FULL_MODEL(
      CimHeaderVocabulary.TYPE_FULL_MODEL,
      CimHeaderVocabulary.TYPE_DIFFERENCE_MODEL,
      md("Model.created"),
      XSDDatatype.XSDdateTime,
      md("Model.version"),
      CimHeaderVocabulary.PREDICATE_SUPERSEDES,
      md("Model.modelingAuthoritySet"),
      md("Model.scenarioTime"),
      null,
      CimHeaderVocabulary.PREDICATE_DEPENDENT_ON,
      Set.of(),
      List.of(
          md("Model.modelingAuthoritySet"),
          CimHeaderVocabulary.PREDICATE_PROFILE,
          md("Model.scenarioTime"),
          CimHeaderVocabulary.PREDICATE_DEPENDENT_ON)),

  /** The header dcat:Dataset or dcatcim:DifferenceSet of the ENTSO-E metadata specification. */
  DATASET(
      CimHeaderVocabulary.TYPE_DATASET,
      CimHeaderVocabulary.TYPE_DIFFERENCE_SET,
      NodeFactory.createURI("http://www.w3.org/ns/prov#generatedAtTime"),
      XSDDatatype.XSDdateTimeStamp,
      dcat("version"),
      CimHeaderVocabulary.PREDICATE_PREVIOUS_VERSION,
      dcat("isVersionOf"),
      dcat("startDate"),
      dcat("endDate"),
      CimHeaderVocabulary.PREDICATE_REQUIRES,
      Set.of(dcat("nextVersion"), dcterms("identifier")),
      List.of(
          dcat("isVersionOf"),
          CimHeaderVocabulary.PREDICATE_CONFORMS_TO,
          dcat("keyword"),
          dcat("startDate"),
          dcat("endDate"),
          dcterms("publisher"),
          dcterms("spatial"),
          CimHeaderVocabulary.PREDICATE_REQUIRES));

  /** The identifier of a dcat:Dataset as text, in addition to its IRI. */
  public static final Node PREDICATE_IDENTIFIER = dcterms("identifier");

  /** The keyword of a dcat:Dataset, for example the short name of its profile. */
  public static final Node PREDICATE_KEYWORD = dcat("keyword");

  /** CIMXML contains no datatypes for these properties, and no profile defines them. */
  private static final Map<Node, RDFDatatype> DATATYPES = Map.of(
      dcat("startDate"), XSDDatatype.XSDdateTimeStamp,
      dcat("endDate"), XSDDatatype.XSDdateTimeStamp,
      DATASET.created, XSDDatatype.XSDdateTimeStamp,
      dcterms("issued"), XSDDatatype.XSDdateTime,
      dcat("temporalResolution"), XSDDatatype.XSDduration);

  private static final Set<Node> DIFFERENCE_CONTAINERS = Set.of(
      CimHeaderVocabulary.GRAPH_FORWARD_DIFFERENCES,
      CimHeaderVocabulary.GRAPH_REVERSE_DIFFERENCES,
      CimHeaderVocabulary.GRAPH_PRECONDITIONS);

  private final Node fullType;
  private final Node differenceType;
  private final Node created;
  private final RDFDatatype createdDatatype;
  private final Node version;
  private final Node previous;
  private final Node identity;
  private final Node start;
  private final Node end;
  private final Node dependency;
  private final Set<Node> onlyForOneVersion;
  private final List<Node> inherited;

  CimHeaderForm(Node fullType, Node differenceType, Node created, RDFDatatype createdDatatype,
      Node version, Node previous, Node identity, Node start, Node end, Node dependency,
      Set<Node> onlyForOneVersion, List<Node> inherited) {
    this.fullType = fullType;
    this.differenceType = differenceType;
    this.created = created;
    this.createdDatatype = createdDatatype;
    this.version = version;
    this.previous = previous;
    this.identity = identity;
    this.start = start;
    this.end = end;
    this.dependency = dependency;
    this.onlyForOneVersion = onlyForOneVersion;
    this.inherited = inherited;
  }

  private static Node md(String name) {
    return NodeFactory.createURI(CimHeaderVocabulary.NS_MD + name);
  }

  private static Node dcat(String name) {
    return NodeFactory.createURI(CimHeaderVocabulary.NS_DCAT + name);
  }

  private static Node dcterms(String name) {
    return NodeFactory.createURI(CimHeaderVocabulary.NS_DCTERMS + name);
  }

  /** The class of a full model. */
  public Node fullType() {
    return fullType;
  }

  /** The class of a difference model. */
  public Node differenceType() {
    return differenceType;
  }

  /** The property with the creation time. */
  public Node created() {
    return created;
  }

  /** The property with the version. */
  public Node version() {
    return version;
  }

  /** The property that refers to the superseded model. */
  public Node previous() {
    return previous;
  }

  /** The property that stays the same for all versions: the authority or dcat:isVersionOf. */
  public Node identity() {
    return identity;
  }

  /** The property with the scenario time, or with the start of the period of validity. */
  public Node start() {
    return start;
  }

  /** The property with the end of the period of validity, or null if the form has none. */
  public Node end() {
    return end;
  }

  /** The property that refers to the models that this model depends on. */
  public Node dependency() {
    return dependency;
  }

  /**
   * Finds the form of a header with a full model.
   *
   * @param header the header graph
   * @return the form, or empty if the graph contains no full model with an IRI
   */
  public static Optional<CimHeaderForm> of(Graph header) {
    return Stream.of(values()).filter(form -> form.fullModel(header).isPresent()).findFirst();
  }

  /**
   * Finds the form of the description of one full model.
   *
   * @param header the graph with the description
   * @param model  the model
   * @return the form, or empty if the graph does not describe the model as a full model
   */
  public static Optional<CimHeaderForm> of(Graph header, Node model) {
    return Stream.of(values())
        .filter(form -> header.contains(model, RDF.type.asNode(), form.fullType))
        .findFirst();
  }

  /**
   * Finds the full model of a header in this form.
   *
   * @param header the header graph
   * @return the IRI of the model, or empty if there is none
   */
  public Optional<Node> fullModel(Graph header) {
    return header.stream(Node.ANY, RDF.type.asNode(), fullType)
        .map(Triple::getSubject)
        .filter(Node::isURI)
        .findFirst();
  }

  /**
   * Checks if a property describes only one version of a model, for example its creation time. The
   * header of the next version must not copy it.
   */
  public boolean isOnlyForOneVersion(Node property) {
    return property.equals(previous) || property.equals(created) || property.equals(version)
        || property.equals(dependency) || onlyForOneVersion.contains(property);
  }

  /** Creates the value for {@link #created()} with the datatype of this form. */
  public Node createdAt(String time) {
    return NodeFactory.createLiteralDT(time, createdDatatype);
  }

  /**
   * Adds the datatype to a value of a dcat:Dataset. A value that is not valid for the datatype does
   * not change.
   */
  public static Triple withDatatype(Triple triple) {
    return withDatatype(triple, DATATYPES.get(triple.getPredicate()));
  }

  /**
   * Adds a datatype to a string.
   *
   * @param triple   the statement
   * @param datatype the datatype, or null for no change
   * @return the statement with the datatype. If the object is no string or not valid for the
   *     datatype, the statement does not change.
   */
  public static Triple withDatatype(Triple triple, RDFDatatype datatype) {
    var value = triple.getObject();
    return datatype != null && value.isLiteral()
        && XSDDatatype.XSDstring.equals(value.getLiteralDatatype())
        && datatype.isValid(value.getLiteralLexicalForm())
        ? Triple.create(triple.getSubject(), triple.getPredicate(),
            NodeFactory.createLiteralDT(value.getLiteralLexicalForm(), datatype))
        : triple;
  }

  /**
   * Creates the header of a difference model from the header of the new full model.
   *
   * @param header     the header of the new full model in this form
   * @param model      the new full model. The difference model gets the same IRI.
   * @param superseded the full model to which the differences apply
   * @return a new graph
   */
  public Graph toDifferenceHeader(Graph header, Node model, Node superseded) {
    var result = GraphFactory.createDefaultGraph();
    header.stream()
        .filter(t -> !t.matches(model, RDF.type.asNode(), Node.ANY))
        .filter(t -> !t.getSubject().equals(model) || !t.getPredicate().equals(previous))
        .forEach(result::add);
    result.add(model, RDF.type.asNode(), differenceType);
    result.add(model, previous, superseded);
    return result;
  }

  /**
   * Creates the header of the full model that a difference model produces.
   *
   * <p>A difference model often contains only the changed properties. The authority, the profiles,
   * the time and the dependencies then come from the superseded model.
   *
   * @param difference      the header of the difference model
   * @param supersededModel the full model to which the differences apply
   * @param superseded      the header of this full model
   * @return a new graph. Its model has the IRI of the difference model.
   */
  public static Graph toFullHeader(CimModelHeader difference, Node supersededModel,
      Graph superseded) {
    var form = difference.isDcatHeader() ? DATASET : FULL_MODEL;
    var model = difference.getModel();
    var result = GraphFactory.createDefaultGraph();
    result.add(model, RDF.type.asNode(), form.fullType);
    difference.stream()
        .filter(t -> t.getSubject().equals(model) || t.getSubject().isBlank())
        .filter(t -> !t.matches(model, RDF.type.asNode(), Node.ANY))
        .filter(t -> !DIFFERENCE_CONTAINERS.contains(t.getPredicate()))
        .forEach(result::add);
    for (var property : form.inherited) {
      if (!difference.contains(model, property, Node.ANY)) {
        superseded.stream(supersededModel, property, Node.ANY)
            .forEach(t -> result.add(model, property, t.getObject()));
      }
    }
    return result;
  }
}
