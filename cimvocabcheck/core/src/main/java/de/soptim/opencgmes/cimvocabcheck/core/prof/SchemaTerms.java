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

import de.soptim.opencgmes.cimxml.graph.CimProfile;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;

/** Knows which schemas declare a class, a property and the subclasses of a class. */
final class SchemaTerms {

  /** A search for the smallest cover tries each combination up to this size. */
  private static final int MAX_EXACT_COVER = 4;

  private final Map<Node, Set<String>> declaring = new HashMap<>();
  private final Map<String, Integer> sizes = new HashMap<>();
  private final Set<String> namespaces = new HashSet<>();

  /** For each class, its direct subclasses by the short name of the schema. */
  private final Map<Node, Map<String, Set<Node>>> subclasses = new HashMap<>();

  private final Map<String, Long> reach = new HashMap<>();

  SchemaTerms(Map<String, CimProfile> schemas) {
    schemas.forEach(this::read);
    subclasses.forEach(
        (type, children) ->
            children.forEach(
                (name, own) -> reach.merge(name, schemasWithout(type, name, own), Long::sum)));
  }

  private void read(String name, Graph graph) {
    int size = 0;
    for (var type : List.of(RDFS.Class.asNode(), RDF.Property.asNode())) {
      for (var term :
          graph
              .find(Node.ANY, RDF.type.asNode(), type)
              .mapWith(t -> t.getSubject())
              .filterKeep(Node::isURI)
              .toList()) {
        declaring.computeIfAbsent(term, t -> new TreeSet<>()).add(name);
        int end = term.getURI().lastIndexOf('#');
        if (end >= 0) {
          namespaces.add(term.getURI().substring(0, end + 1));
        }
        size++;
      }
    }
    sizes.put(name, size);
    graph
        .find(Node.ANY, RDFS.subClassOf.asNode(), Node.ANY)
        .forEach(
            t ->
                subclasses
                    .computeIfAbsent(t.getObject(), c -> new TreeMap<>())
                    .computeIfAbsent(name, n -> new HashSet<>())
                    .add(t.getSubject()));
  }

  /** Counts the other schemas that declare a class, but not all of its subclasses in a schema. */
  private long schemasWithout(Node type, String name, Set<Node> own) {
    var children = subclasses.get(type);
    return declaring(type).stream()
        .filter(other -> !other.equals(name))
        .filter(other -> !children.getOrDefault(other, Set.of()).containsAll(own))
        .count();
  }

  /** The short names of the schemas that declare a term. */
  Set<String> declaring(Node term) {
    return declaring.getOrDefault(term, Set.of());
  }

  boolean isInKnownNamespace(Node term) {
    return namespaces.stream().anyMatch(term.getURI()::startsWith);
  }

  /** How often other schemas get subclasses from a schema. The equipment has the highest number. */
  long reach(String name) {
    return reach.getOrDefault(name, 0L);
  }

  /** All direct and indirect subclasses that the selected schemas declare. */
  Set<Node> subclassesOf(Node type, Predicate<String> isUsed) {
    var found = new HashSet<Node>();
    var next = new ArrayDeque<Node>(List.of(type));
    while (!next.isEmpty()) {
      subclasses
          .getOrDefault(next.pop(), Map.of())
          .forEach(
              (name, children) -> {
                if (isUsed.test(name)) {
                  children.stream().filter(found::add).forEach(next::add);
                }
              });
    }
    return found;
  }

  /**
   * The smallest set of schemas that declares all terms. If more than one is possible, the
   * preferred schemas come first, then the larger ones. The result is deterministic.
   */
  List<String> cover(Collection<Node> terms, Set<String> preferred) {
    var open = terms.stream().map(this::declaring).collect(Collectors.toSet());
    var candidates =
        open.stream()
            .flatMap(Set::stream)
            .distinct()
            .sorted(
                Comparator.<String, Boolean>comparing(name -> !preferred.contains(name))
                    .thenComparing(name -> -sizes.get(name))
                    .thenComparing(Comparator.naturalOrder()))
            .toList();
    for (int size = 0; size <= Math.min(candidates.size(), MAX_EXACT_COVER); size++) {
      var found = cover(open, candidates, 0, size, new ArrayList<>());
      if (!found.isEmpty() || open.isEmpty()) {
        return found.stream().sorted().toList();
      }
    }
    return largeCover(open, candidates);
  }

  /** Tries all combinations of one size. The result is empty if there is none. */
  private static List<String> cover(
      Set<Set<String>> open, List<String> candidates, int from, int size, List<String> chosen) {
    if (size == 0) {
      return open.stream().allMatch(names -> names.stream().anyMatch(chosen::contains))
          ? List.copyOf(chosen)
          : List.of();
    }
    for (int i = from; i <= candidates.size() - size; i++) {
      chosen.add(candidates.get(i));
      var found = cover(open, candidates, i + 1, size - 1, chosen);
      chosen.remove(chosen.size() - 1);
      if (!found.isEmpty()) {
        return found;
      }
    }
    return List.of();
  }

  /** So many schemas are unusual. Then a result that is not the smallest is sufficient. */
  private static List<String> largeCover(Set<Set<String>> open, List<String> candidates) {
    var result = new TreeSet<String>();
    var rest = new HashSet<>(open);
    while (!rest.isEmpty()) {
      var best =
          candidates.stream()
              .max(
                  Comparator.comparingLong(
                      name -> rest.stream().filter(names -> names.contains(name)).count()))
              .orElseThrow();
      result.add(best);
      rest.removeIf(names -> names.contains(best));
    }
    return List.copyOf(result);
  }
}
