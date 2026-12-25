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

import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.riot.RDFFormat;
import org.apache.jena.riot.RDFWriter;
import org.apache.jena.sparql.graph.GraphFactory;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;

/**
 * The description of one profile in the W3C Profiles Vocabulary (DX-PROF): its schema, its SHACL
 * files, and the profiles that it needs.
 *
 * <p>ENTSO-E publishes such files for CGMES 3.0. {@code prof:isProfileOf} is used there with the
 * meaning "needs", and this type uses the same meaning. The targets have no version.
 *
 * @param token        the short name, for example {@code SSH}
 * @param iri          the identifier of the profile without a version
 * @param versionIri   the identifier of the version, the same as in the RDFS file, or {@code null}
 * @param dependencies the identifiers of the profiles that this profile needs
 * @param resources    the schema and the SHACL files
 * @param graph        all statements of the description, also those without a component here
 */
public record ProfProfile(String token, String iri, String versionIri, List<String> dependencies,
                          List<ProfResource> resources, Graph graph) {

  /** The namespace of DX-PROF. */
  public static final String NS_PROF = "http://www.w3.org/ns/dx/prof/";

  private static final String NS_DCTERMS = "http://purl.org/dc/terms/";
  private static final String NS_DCAT = "http://www.w3.org/ns/dcat#";
  private static final Node SHACL = NodeFactory.createURI("http://www.w3.org/ns/shacl");
  private static final Node TYPE_PROFILE = prof("Profile");
  private static final Node TYPE_RESOURCE_DESCRIPTOR = prof("ResourceDescriptor");
  private static final Node IS_PROFILE_OF = prof("isProfileOf");
  private static final Node HAS_RESOURCE = prof("hasResource");
  private static final Node HAS_ROLE = prof("hasRole");
  private static final Node HAS_ARTIFACT = prof("hasArtifact");
  private static final Node HAS_TOKEN = prof("hasToken");
  private static final Node KEYWORD = NodeFactory.createURI(NS_DCAT + "keyword");
  private static final Node CONFORMS_TO = NodeFactory.createURI(NS_DCTERMS + "conformsTo");
  private static final Node PROVENANCE = NodeFactory.createURI(NS_DCTERMS + "provenance");
  private static final Set<Node> COPIED_FROM_SCHEMA =
      Set.of(KEYWORD, OWL2.versionIRI.asNode(), OWL2.versionInfo.asNode());

  /** Requires a token and an identifier, and copies the lists. */
  public ProfProfile {
    Objects.requireNonNull(token, "token");
    Objects.requireNonNull(iri, "iri");
    Objects.requireNonNull(graph, "graph");
    dependencies = List.copyOf(dependencies);
    resources = List.copyOf(resources);
  }

  private static Node prof(String name) {
    return NodeFactory.createURI(NS_PROF + name);
  }

  /**
   * Finds all profiles in a graph, sorted by their identifiers.
   *
   * <p>The reader accepts the form that ENTSO-E publishes. If a description has no token, its
   * keyword applies. The files set a base in the namespace of W3C, thus only the last part of
   * {@code prof:hasArtifact} is useful.
   *
   * @return an empty list if the graph describes no profile
   * @throws IllegalArgumentException if a description has no token and no keyword
   */
  public static List<ProfProfile> read(Graph graph) {
    return graph.find(Node.ANY, RDF.type.asNode(), TYPE_PROFILE).mapWith(t -> t.getSubject())
        .toList().stream()
        .sorted(Comparator.comparing(Node::toString))
        .map(subject -> read(graph, subject))
        .toList();
  }

  private static ProfProfile read(Graph graph, Node subject) {
    var token = value(graph, subject, HAS_TOKEN);
    if (token == null) {
      token = value(graph, subject, KEYWORD);
    }
    if (token == null || token.isEmpty()) {
      throw new IllegalArgumentException(
          "The description of the profile " + subject + " has no correct prof:hasToken.");
    }
    var own = GraphFactory.createDefaultGraph();
    copy(graph, subject, own);
    var resources = new ArrayList<ProfResource>();
    graph.find(subject, HAS_RESOURCE, Node.ANY).mapWith(t -> t.getObject()).toList()
        .forEach(resource -> {
          copy(graph, resource, own);
          var artifact = value(graph, resource, HAS_ARTIFACT);
          resources.add(new ProfResource(
              resource.toString(),
              ProfRole.of(value(graph, resource, HAS_ROLE)),
              artifact == null ? null : lastPart(artifact),
              value(graph, resource, RDFS.label.asNode())));
        });
    resources.sort(Comparator.comparing(ProfResource::iri));
    return new ProfProfile(token, subject.toString(),
        value(graph, subject, OWL2.versionIRI.asNode()),
        values(graph, subject, IS_PROFILE_OF), resources, own);
  }

  /** Copies the statements about a node, and about the blank nodes that belong to it. */
  private static void copy(Graph from, Node start, Graph to) {
    var done = new HashSet<Node>();
    var next = new ArrayDeque<Node>(List.of(start));
    while (!next.isEmpty()) {
      var node = next.pop();
      if (done.add(node)) {
        from.find(node, Node.ANY, Node.ANY).forEach(t -> {
          to.add(t);
          if (t.getObject().isBlank()) {
            next.add(t.getObject());
          }
        });
      }
    }
  }

  /**
   * Makes a new description.
   *
   * @param token        the short name
   * @param iri          the identifier without a version
   * @param versionIri   the identifier of the version, or {@code null}
   * @param schema       the RDFS graph. The metadata of its ontology header is copied.
   * @param dependencies the identifiers of the necessary profiles
   * @param resources    the schema and the SHACL files
   * @param provenance   a note that tells who or what made the description, or {@code null}
   */
  public static ProfProfile create(String token, String iri, String versionIri, Graph schema,
                                   List<String> dependencies, List<ProfResource> resources,
                                   String provenance) {
    var graph = GraphFactory.createDefaultGraph();
    var subject = NodeFactory.createURI(iri);
    schema.find(Node.ANY, RDF.type.asNode(), OWL2.Ontology.asNode())
        .mapWith(t -> t.getSubject()).nextOptional()
        .ifPresent(header -> schema.find(header, Node.ANY, Node.ANY)
            .filterKeep(t -> t.getPredicate().getURI().startsWith(NS_DCTERMS)
                || COPIED_FROM_SCHEMA.contains(t.getPredicate()))
            .filterDrop(t -> t.getObject().isBlank())
            .forEach(t -> graph.add(subject, t.getPredicate(), t.getObject())));
    graph.add(subject, RDF.type.asNode(), TYPE_PROFILE);
    graph.add(subject, HAS_TOKEN, NodeFactory.createLiteralString(token));
    if (provenance != null) {
      graph.add(subject, PROVENANCE, NodeFactory.createLiteralString(provenance));
    }
    dependencies.forEach(target ->
        graph.add(subject, IS_PROFILE_OF, NodeFactory.createURI(target)));
    resources.forEach(resource -> add(graph, subject, resource));
    return new ProfProfile(token, iri, versionIri, dependencies, resources, graph);
  }

  private static void add(Graph graph, Node subject, ProfResource resource) {
    var node = NodeFactory.createURI(resource.iri());
    graph.add(subject, HAS_RESOURCE, node);
    graph.add(node, RDF.type.asNode(), TYPE_RESOURCE_DESCRIPTOR);
    graph.add(node, HAS_ROLE, NodeFactory.createURI(resource.role().iri()));
    if (resource.role() != ProfRole.VOCABULARY) {
      graph.add(node, CONFORMS_TO, SHACL);
    }
    if (resource.fileName() != null) {
      // RDF/XML cannot contain a relative IRI without a base. The reader accepts the two forms.
      graph.add(node, HAS_ARTIFACT, NodeFactory.createLiteralString(resource.fileName()));
    }
    if (resource.label() != null) {
      graph.add(node, RDFS.label.asNode(), NodeFactory.createLiteralString(resource.label()));
    }
  }

  /** Writes RDF/XML, the format that ENTSO-E uses. */
  public void write(OutputStream out) {
    var result = GraphFactory.createDefaultGraph();
    graph.find().forEach(result::add);
    result.getPrefixMapping()
        .setNsPrefix("prof", NS_PROF)
        .setNsPrefix("dcterms", NS_DCTERMS)
        .setNsPrefix("dcat", NS_DCAT)
        .setNsPrefix("owl", OWL2.getURI())
        .setNsPrefix("rdfs", RDFS.getURI());
    RDFWriter.source(result).format(RDFFormat.RDFXML_PLAIN).output(out);
  }

  static String lastPart(String iri) {
    return iri.substring(Math.max(iri.lastIndexOf('/'), iri.lastIndexOf('#')) + 1);
  }

  private static String value(Graph graph, Node subject, Node predicate) {
    var values = values(graph, subject, predicate);
    return values.isEmpty() ? null : values.get(0);
  }

  private static List<String> values(Graph graph, Node subject, Node predicate) {
    return graph.find(subject, predicate, Node.ANY).mapWith(t -> t.getObject()).toList().stream()
        .map(node -> node.isLiteral() ? node.getLiteralLexicalForm() : node.toString())
        .map(String::strip)
        .sorted()
        .toList();
  }
}
