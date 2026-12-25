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

import de.soptim.opencgmes.cimvocabcheck.core.SparqlValidationApi;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ProfDependency.Kind;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ValidationPlan.Reason;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ValidationPlan.Run;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ValidationPlan.Skipped;
import de.soptim.opencgmes.cimxml.graph.CimProfile;
import de.soptim.opencgmes.cimxml.prof.ProfProfile;
import de.soptim.opencgmes.cimxml.prof.ProfResource;
import de.soptim.opencgmes.cimxml.prof.ProfRole;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;

/**
 * Knows which SHACL files belong to which profile, and which schemas and data they need.
 *
 * <p>The DX-PROF descriptions supply these facts. The catalog also finds them itself, from the
 * classes and properties that the shapes and their embedded SPARQL use. Thus it can make a missing
 * description ({@link #derive}), and it finds problems in an existing one ({@link
 * ProfileInfo#findings()}). A description has priority over the analysis.
 *
 * <p>All inputs are one release set: a dependency without a version means the profile of this set.
 * Instances are immutable and safe for use by multiple threads.
 */
public final class ProfCatalog {

  private static final List<String> HEADER_VOCABULARIES =
      List.of(
          "http://iec.ch/TC57/61970-552/",
          "http://www.w3.org/ns/dcat#",
          "http://purl.org/dc/terms/",
          "http://www.w3.org/ns/prov#",
          "https://cim4.eu/ns/dcatcim");

  /** A shorter start of an IRI is only a scheme, for example {@code https://}. */
  private static final int MIN_IRI_START = 8;

  /** Terms that more profiles declare, for example IdentifiedObject.name, belong to all of them. */
  private static final int MAX_OWNERS = 2;

  private final Map<String, CimProfile> schemas;
  private final Map<String, ProfProfile> descriptions = new TreeMap<>();
  private final SchemaTerms terms;

  /** For each profile, the profiles that it needs directly. */
  private final Map<String, Set<String>> needs = new TreeMap<>();

  private final Map<String, ShapesInfo> shapes = new TreeMap<>();
  private final List<ProfileInfo> profiles;

  /** The terms of one SHACL file. */
  private record UsedTerms(
      ShapesGraph shapes,
      List<String> versionIris,
      Set<Node> known,
      Set<Node> classes,
      boolean usesHeader,
      List<String> unknown) {}

  /**
   * Analyses the inputs.
   *
   * @param api finds the terms in the shapes. Its schema index must contain the schemas.
   * @param schemas the RDFS schemas by their short names, for example {@code EQ}
   * @param descriptions the known descriptions. A token must be the short name of a schema, other
   *     descriptions have no effect.
   * @param shapes the SHACL files
   */
  public ProfCatalog(
      SparqlValidationApi api,
      Map<String, CimProfile> schemas,
      Collection<ProfProfile> descriptions,
      Collection<ShapesGraph> shapes) {
    this.schemas = new TreeMap<>(schemas);
    this.terms = new SchemaTerms(this.schemas);
    descriptions.forEach(item -> this.descriptions.put(item.token(), item));
    for (var name : this.schemas.keySet()) {
      var direct = new TreeSet<String>();
      var description = this.descriptions.get(name);
      if (description != null) {
        description.dependencies().forEach(iri -> findProfile(iri).ifPresent(direct::add));
      }
      needs.put(name, direct);
    }
    var used = new ArrayList<UsedTerms>();
    shapes.forEach(item -> used.add(usedTerms(api, item)));
    used.forEach(item -> this.shapes.put(item.shapes().id(), analyse(item)));
    // The first step finds what each profile needs. With this knowledge, the second step finds the
    // profile of more shapes.
    this.schemas.keySet().stream()
        .filter(name -> !this.descriptions.containsKey(name))
        .forEach(name -> needs.put(name, needsOfOwnShapes(name)));
    used.forEach(item -> this.shapes.put(item.shapes().id(), analyse(item)));
    this.profiles = this.schemas.keySet().stream().map(this::profile).toList();
  }

  // Inputs

  private Set<String> needsOfOwnShapes(String name) {
    return shapes.values().stream()
        .filter(item -> item.profiles().equals(List.of(name)))
        .flatMap(item -> item.dependencies().stream())
        .map(ProfDependency::profile)
        .collect(Collectors.toCollection(TreeSet::new));
  }

  private UsedTerms usedTerms(SparqlValidationApi api, ShapesGraph item) {
    var classes = api.getShaclClassDependencies(item.graph());
    var known = new TreeSet<Node>(Comparator.comparing(Node::getURI));
    var unknown = new TreeSet<String>();
    boolean usesHeader = false;
    for (var term :
        Stream.concat(classes.stream(), api.getShaclPropertyDependencies(item.graph()).stream())
            .filter(Node::isURI)
            .collect(Collectors.toSet())) {
      if (HEADER_VOCABULARIES.stream().anyMatch(term.getURI()::startsWith)) {
        usesHeader = true;
      } else if (!terms.declaring(term).isEmpty()) {
        known.add(term);
      } else if (terms.isInKnownNamespace(term)) {
        unknown.add(term.getURI());
      }
    }
    return new UsedTerms(
        item,
        objects(item.graph(), OWL2.versionIRI.asNode()),
        known,
        classes.stream().filter(known::contains).collect(Collectors.toSet()),
        usesHeader,
        List.copyOf(unknown));
  }

  private static List<String> objects(Graph graph, Node predicate) {
    return graph
        .find(Node.ANY, predicate, Node.ANY)
        .mapWith(t -> text(t.getObject()))
        .toList()
        .stream()
        .sorted()
        .toList();
  }

  private static String text(Node node) {
    return (node.isLiteral() ? node.getLiteralLexicalForm() : node.toString()).strip();
  }

  /** Finds the short name of a profile for an IRI with or without a version. */
  Optional<String> findProfile(String iri) {
    return descriptions.values().stream()
        .filter(item -> iri.equals(item.iri()) || iri.equals(item.versionIri()))
        .map(ProfProfile::token)
        .filter(schemas::containsKey)
        .findFirst()
        .or(() -> findSchema(name -> iri.equals(iriOf(name))))
        .or(() -> findSchema(name -> versionsOf(name).contains(iri)))
        .or(() -> findSchema(name -> schemas.get(name).isMeantBy(iri)));
  }

  private Optional<String> findSchema(Predicate<String> isMeant) {
    return schemas.keySet().stream().filter(isMeant).findFirst();
  }

  /** The IRI of a profile without a description. ENTSO-E uses the ontology header of the schema. */
  private String iriOf(String name) {
    return schemas
        .get(name)
        .find(Node.ANY, RDF.type.asNode(), OWL2.Ontology.asNode())
        .mapWith(Triple::getSubject)
        .filterKeep(Node::isURI)
        .nextOptional()
        .map(Node::getURI)
        .orElseGet(() -> versionedIri(name) + "#Ontology");
  }

  private String versionedIri(String name) {
    var versions = versionsOf(name);
    return versions.isEmpty() ? "urn:opencgmes:profile:" + name : versions.get(0);
  }

  List<String> versionsOf(String name) {
    var versions = schemas.get(name).getOwlVersionIris();
    return versions == null
        ? List.of()
        : versions.stream().map(ProfCatalog::text).sorted().toList();
  }

  // Analysis

  private ShapesInfo analyse(UsedTerms used) {
    var listed = listedRoles(used);
    if (!listed.isEmpty()) {
      var role =
          listed.containsValue(ProfRole.CONSTRAINTS) ? ProfRole.CONSTRAINTS : ProfRole.VALIDATION;
      return info(used, listed.keySet(), role, true, dependencies(listed.keySet(), used));
    }
    var owners = owners(used);
    var dependencies = owners.isEmpty() ? List.<ProfDependency>of() : dependencies(owners, used);
    boolean isAlone =
        !owners.isEmpty() && dependencies.stream().allMatch(item -> item.kind() == Kind.HIERARCHY);
    var role = isAlone ? ProfRole.CONSTRAINTS : ProfRole.VALIDATION;
    return info(used, owners, role, false, dependencies);
  }

  private static ShapesInfo info(
      UsedTerms used,
      Collection<String> owners,
      ProfRole role,
      boolean isListed,
      List<ProfDependency> dependencies) {
    return new ShapesInfo(
        used.shapes().id(),
        used.shapes().name(),
        used.shapes().fileName(),
        used.versionIris(),
        owners.stream().sorted().toList(),
        role,
        isListed,
        dependencies,
        used.usesHeader(),
        used.unknown());
  }

  /** The profiles whose descriptions contain the shapes, with the role in each description. */
  private Map<String, ProfRole> listedRoles(UsedTerms used) {
    var bare = info(used, List.of(), ProfRole.OTHER, false, List.of());
    var listed = new TreeMap<String, ProfRole>();
    descriptions.values().stream()
        .filter(item -> schemas.containsKey(item.token()))
        .forEach(
            item ->
                shapesOf(item)
                    .filter(bare::isMeantBy)
                    .findFirst()
                    .ifPresent(resource -> listed.put(item.token(), resource.role())));
    // The description of the equipment by ENTSO-E also contains the shapes of the boundary. They
    // give incorrect results for usual equipment.
    var meant = listed.keySet().stream().filter(name -> isNamedIn(name, used)).toList();
    if (!meant.isEmpty()) {
      listed.keySet().retainAll(meant);
    }
    return listed;
  }

  static Stream<ProfResource> shapesOf(ProfProfile description) {
    return description.resources().stream()
        .filter(resource -> resource.role() != ProfRole.VOCABULARY);
  }

  /** The profiles of shapes without a description. None means the data of all profiles. */
  private Set<String> owners(UsedTerms used) {
    if (used.known().isEmpty()) {
      // For example, shapes for all identifiers, or only for the headers.
      return Set.of();
    }
    var complete =
        modelProfiles()
            .filter(name -> used.known().stream().allMatch(t -> terms.declaring(t).contains(name)))
            .toList();
    if (complete.size() > MAX_OWNERS) {
      return Set.of();
    }
    if (!complete.isEmpty()) {
      // The equipment and the state variables both declare Switch. Only the IRI of the shapes can
      // tell which one is meant.
      var meant = complete.stream().filter(name -> isNamedIn(name, used)).toList();
      return Set.copyOf(meant.isEmpty() ? complete : meant);
    }
    var cover = terms.cover(used.known(), Set.of());
    // The shapes belong to the profile that needs all others, for example SV and not EQ.
    return cover.stream()
        .filter(name -> closure(List.of(name)).containsAll(cover))
        .findFirst()
        .or(() -> cover.stream().filter(name -> isNamedIn(name, used)).findFirst())
        .map(Set::of)
        .orElse(Set.of());
  }

  /**
   * Tests whether the IRI of the shapes starts with the IRI of a profile without its version.
   * ENTSO-E does this.
   */
  private boolean isNamedIn(String name, UsedTerms used) {
    return objects(schemas.get(name), OWL2.versionIRI.asNode()).stream()
        .map(iri -> iri.substring(0, iri.lastIndexOf('/') + 1))
        .filter(start -> start.length() > MIN_IRI_START)
        .anyMatch(start -> used.versionIris().stream().anyMatch(iri -> iri.startsWith(start)));
  }

  private Stream<String> modelProfiles() {
    return schemas.entrySet().stream()
        .filter(entry -> !entry.getValue().isHeaderProfile())
        .map(Map.Entry::getKey);
  }

  private List<ProfDependency> dependencies(Set<String> owners, UsedTerms used) {
    var foreign =
        used.known().stream()
            .filter(term -> terms.declaring(term).stream().noneMatch(owners::contains))
            .toList();
    var preferred = closure(owners);
    var cover = terms.cover(foreign, preferred);
    var result = new ArrayList<ProfDependency>();
    for (var name : cover) {
      result.add(
          new ProfDependency(
              name,
              Kind.VOCABULARY,
              foreign.stream()
                  .filter(term -> terms.declaring(term).contains(name))
                  .map(Node::getURI)
                  .limit(ProfDependency.MAX_TERMS)
                  .toList()));
    }
    var known = new TreeSet<>(preferred);
    known.addAll(cover);
    hierarchy(owners, used, known).ifPresent(result::add);
    return List.copyOf(result);
  }

  /**
   * If the shapes select a class and only other schemas declare its subclasses, exactly one of
   * these schemas is necessary.
   */
  private Optional<ProfDependency> hierarchy(
      Set<String> owners, UsedTerms used, Set<String> known) {
    var suppliers = new HashMap<String, Integer>();
    var causes = new HashMap<String, Set<String>>();
    for (var type : used.classes()) {
      int own = terms.subclassesOf(type, owners::contains).size();
      if (terms.subclassesOf(type, name -> owners.contains(name) || known.contains(name)).size()
          > own) {
        // A schema that is necessary for a different reason already supplies the subclasses.
        continue;
      }
      modelProfiles()
          .filter(name -> !owners.contains(name))
          .forEach(
              name -> {
                int more =
                    terms.subclassesOf(type, i -> owners.contains(i) || i.equals(name)).size()
                        - own;
                if (more > 0) {
                  suppliers.merge(name, more, Integer::sum);
                  causes.computeIfAbsent(name, n -> new TreeSet<>()).add(type.getURI());
                }
              });
    }
    return suppliers.entrySet().stream()
        .max(
            Comparator.<Map.Entry<String, Integer>>comparingLong(
                    entry -> terms.reach(entry.getKey()))
                .thenComparing(Map.Entry.comparingByValue())
                .thenComparing(Map.Entry.<String, Integer>comparingByKey().reversed()))
        .map(Map.Entry::getKey)
        .map(
            name ->
                new ProfDependency(
                    name,
                    Kind.HIERARCHY,
                    causes.get(name).stream().limit(ProfDependency.MAX_TERMS).toList()));
  }

  // Results

  private ProfileInfo profile(String name) {
    var own = shapes.values().stream().filter(item -> item.profiles().contains(name)).toList();
    var found = new LinkedHashMap<String, ProfDependency>();
    own.stream()
        .flatMap(item -> item.dependencies().stream())
        .filter(item -> !item.profile().equals(name))
        .forEach(item -> found.merge(item.kind() + item.profile(), item, ProfCatalog::merge));
    var dependencies = List.copyOf(found.values());
    var description = descriptions.get(name);
    var direct = new TreeSet<>(needs.get(name));
    if (description == null) {
      dependencies.forEach(item -> direct.add(item.profile()));
      direct.remove(name);
    }
    return new ProfileInfo(
        name,
        description != null,
        List.copyOf(direct),
        dependencies,
        own.stream().map(ShapesInfo::id).toList(),
        description == null
            ? List.of()
            : new ProfChecker(this, description, own, dependencies).findings());
  }

  private static ProfDependency merge(ProfDependency a, ProfDependency b) {
    var merged =
        Stream.concat(a.terms().stream(), b.terms().stream())
            .distinct()
            .sorted()
            .limit(ProfDependency.MAX_TERMS)
            .toList();
    return new ProfDependency(a.profile(), a.kind(), merged);
  }

  /** All profiles, sorted by their short names. */
  public List<ProfileInfo> profiles() {
    return profiles;
  }

  /** All SHACL files, sorted by their identifiers. */
  public Collection<ShapesInfo> shapes() {
    return List.copyOf(shapes.values());
  }

  /** The description that the catalog got for a profile. */
  public Optional<ProfProfile> description(String token) {
    return Optional.ofNullable(descriptions.get(token));
  }

  /**
   * The profiles and all profiles that they need directly or indirectly. The dependencies can
   * contain cycles.
   *
   * @param tokens short names of profiles
   */
  public Set<String> closure(Collection<String> tokens) {
    var result = new TreeSet<String>();
    var next = new ArrayDeque<>(tokens);
    while (!next.isEmpty()) {
      var name = next.pop();
      if (result.add(name)) {
        next.addAll(needs.getOrDefault(name, Set.of()));
      }
    }
    return result;
  }

  /** The {@code rdfs:subClassOf} statements between the classes of some schemas. */
  public List<Triple> subclassStatements(Collection<String> tokens) {
    return tokens.stream()
        .filter(schemas::containsKey)
        .flatMap(
            name ->
                schemas
                    .get(name)
                    .find(Node.ANY, RDFS.subClassOf.asNode(), Node.ANY)
                    .toList()
                    .stream())
        .filter(t -> t.getSubject().isURI() && t.getObject().isURI())
        .distinct()
        .toList();
  }

  /**
   * Makes a description from the schema and the shapes, also if there is one already.
   *
   * <p>A SHACL file gets its {@code owl:versionIRI} as the identifier, as in the files of ENTSO-E.
   * Shapes for the data of all profiles are in each description.
   *
   * @param token the short name of the profile
   * @param provenance a note that tells what made the description, or {@code null}
   * @throws IllegalArgumentException if there is no schema with this short name
   */
  public ProfProfile derive(String token, String provenance) {
    if (!schemas.containsKey(token)) {
      throw new IllegalArgumentException("There is no schema for the profile " + token + ".");
    }
    var resources = new ArrayList<ProfResource>();
    resources.add(
        new ProfResource(versionedIri(token) + "/vocabulary", ProfRole.VOCABULARY, null, null));
    shapes.values().stream()
        .filter(item -> item.profiles().contains(token) || item.profiles().isEmpty())
        .forEach(
            item ->
                resources.add(
                    new ProfResource(
                        item.versionIris().size() == 1 ? item.versionIris().get(0) : item.id(),
                        item.role(),
                        item.fileName(),
                        item.name())));
    var dependencies =
        profiles.stream()
            .filter(item -> item.token().equals(token))
            .flatMap(item -> neededBy(item).stream())
            .map(this::iriOf)
            .toList();
    var versions = versionsOf(token);
    return ProfProfile.create(
        token,
        iriOf(token),
        versions.isEmpty() ? null : versions.get(0),
        schemas.get(token),
        dependencies,
        resources,
        provenance);
  }

  /** What the analysis found. A description that exists does not change the result. */
  private Set<String> neededBy(ProfileInfo item) {
    var result = new TreeSet<String>();
    if (!item.described()) {
      result.addAll(item.needs());
    }
    item.dependencies().forEach(need -> result.add(need.profile()));
    return result;
  }

  // Validation

  /**
   * Selects the data and the schemas for each SHACL file. A file for more than one profile gets one
   * run on the data of all of them.
   *
   * @param data the available data
   * @param isSelected selects the SHACL files
   */
  public ValidationPlan plan(InstanceGraphs data, Predicate<ShapesInfo> isSelected) {
    var runs = new ArrayList<Run>();
    var skipped = new ArrayList<Skipped>();
    shapes.values().stream()
        .filter(isSelected)
        .forEach(
            item ->
                reasonToSkip(item, data)
                    .ifPresentOrElse(
                        reason -> skipped.add(new Skipped(item, reason)),
                        () -> {
                          var run =
                              item.profiles().isEmpty() ? runOnAll(item, data) : run(item, data);
                          if (!run.graphs().isEmpty()) {
                            runs.add(run);
                          }
                        }));
    return new ValidationPlan(runs, skipped);
  }

  private Optional<Reason> reasonToSkip(ShapesInfo item, InstanceGraphs data) {
    // ENTSO-E writes this condition only into the names of the files.
    if (item.name().contains("NotSolvedMAS")) {
      if (data.solved()) {
        return Optional.of(Reason.DATA_IS_SOLVED);
      }
    } else if (item.name().contains("SolvedMAS") && !data.solved()) {
      return Optional.of(Reason.DATA_IS_NOT_SOLVED);
    }
    boolean hasData =
        item.profiles().isEmpty()
            || item.profiles().stream().anyMatch(name -> !data.of(name).isEmpty())
            || isForHeaders(item) && !data.headers().isEmpty();
    return hasData ? Optional.empty() : Optional.of(Reason.NO_DATA);
  }

  private boolean isForHeaders(ShapesInfo item) {
    return item.profiles().stream().anyMatch(name -> schemas.get(name).isHeaderProfile());
  }

  private Run runOnAll(ShapesInfo item, InstanceGraphs data) {
    var graphs = new TreeSet<String>();
    data.byProfile().values().forEach(graphs::addAll);
    graphs.addAll(data.headers());
    graphs.addAll(data.shared());
    return new Run(
        item, List.copyOf(graphs), withSchema(closure(data.byProfile().keySet())), List.of());
  }

  private Run run(ShapesInfo item, InstanceGraphs data) {
    boolean isForHeaders = isForHeaders(item);
    var graphs = new TreeSet<String>();
    item.profiles().forEach(name -> graphs.addAll(data.of(name)));
    if (isForHeaders || item.usesHeader()) {
      graphs.addAll(data.headers());
    }
    if (!isForHeaders) {
      graphs.addAll(data.shared());
    }
    var evident =
        item.dependencies().stream()
            .map(ProfDependency::profile)
            .collect(Collectors.toCollection(TreeSet::new));
    var used = new TreeSet<>(closure(item.profiles()));
    used.addAll(evident);
    var necessary = new TreeSet<String>();
    item.dependencies().stream()
        .filter(need -> need.kind() == Kind.VOCABULARY)
        .forEach(need -> necessary.add(need.profile()));
    if (item.role() == ProfRole.VALIDATION) {
      necessary.addAll(used);
    }
    var missing = new TreeSet<String>();
    for (var name : necessary) {
      graphs.addAll(data.of(name));
      if (data.of(name).isEmpty() && !item.profiles().contains(name) && evident.contains(name)) {
        missing.add(name);
      }
    }
    return new Run(item, List.copyOf(graphs), withSchema(used), List.copyOf(missing));
  }

  private List<String> withSchema(Collection<String> tokens) {
    return tokens.stream().filter(schemas::containsKey).sorted().toList();
  }
}
