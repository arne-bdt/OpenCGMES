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

import de.soptim.opencgmes.cimvocabcheck.core.prof.ProfDependency.Kind;
import de.soptim.opencgmes.cimvocabcheck.core.prof.ProfFinding.Code;
import de.soptim.opencgmes.cimxml.prof.ProfProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Compares the description of one profile with the schemas, the shapes and the analysis. */
final class ProfChecker {

  private static final int MAX_EXAMPLES = 3;

  private final ProfCatalog catalog;
  private final ProfProfile description;
  private final List<ShapesInfo> own;
  private final List<ProfDependency> found;
  private final List<ProfFinding> findings = new ArrayList<>();

  /**
   * Prepares the comparison.
   *
   * @param own the shapes of the profile
   * @param found the dependencies that the analysis found
   */
  ProfChecker(
      ProfCatalog catalog,
      ProfProfile description,
      List<ShapesInfo> own,
      List<ProfDependency> found) {
    this.catalog = catalog;
    this.description = description;
    this.own = own;
    this.found = found;
  }

  List<ProfFinding> findings() {
    checkVersion();
    checkShapes();
    checkProfiles();
    checkEvidence();
    checkDeclaredNeeds();
    return List.copyOf(findings);
  }

  private void add(Code code, String message) {
    findings.add(new ProfFinding(code, message));
  }

  private void checkVersion() {
    var versions = catalog.versionsOf(description.token());
    if (description.versionIri() != null
        && !versions.isEmpty()
        && !versions.contains(description.versionIri())) {
      add(
          Code.VERSION_MISMATCH,
          "The description is for the version "
              + description.versionIri()
              + ", but the schema has the version "
              + versions
              + ".");
    }
  }

  private void checkShapes() {
    ProfCatalog.shapesOf(description)
        .filter(resource -> catalog.shapes().stream().noneMatch(s -> s.isMeantBy(resource)))
        .forEach(
            resource ->
                add(
                    Code.SHAPES_NOT_FOUND,
                    "There are no shapes for the resource "
                        + (resource.fileName() == null ? resource.iri() : resource.fileName())
                        + "."));
    var others =
        catalog.shapes().stream()
            .filter(item -> !item.profiles().contains(description.token()))
            .filter(item -> ProfCatalog.shapesOf(description).anyMatch(item::isMeantBy))
            .map(ShapesInfo::name)
            .collect(Collectors.joining(", "));
    if (!others.isEmpty()) {
      add(
          Code.SHAPES_OF_OTHER_PROFILE,
          "The IRI of these shapes contains a different profile, thus they apply only to that"
              + " profile: "
              + others
              + ".");
    }
  }

  private void checkProfiles() {
    description.dependencies().stream()
        .filter(iri -> catalog.findProfile(iri).isEmpty())
        .forEach(
            iri ->
                add(
                    Code.PROFILE_NOT_FOUND,
                    "There is no schema for the necessary profile " + iri + "."));
  }

  private void checkEvidence() {
    var declared = catalog.closure(List.of(description.token()));
    found.stream()
        .filter(item -> !declared.contains(item.profile()))
        .forEach(
            item ->
                add(
                    item.kind() == Kind.VOCABULARY
                        ? Code.MISSING_DEPENDENCY
                        : Code.MISSING_HIERARCHY,
                    "The shapes use names from "
                        + item.profile()
                        + ", but the description does not contain this profile. Examples: "
                        + item.terms().stream()
                            .limit(MAX_EXAMPLES)
                            .map(ProfChecker::localName)
                            .collect(Collectors.joining(", "))
                        + "."));
  }

  private void checkDeclaredNeeds() {
    var name = description.token();
    var direct =
        description.dependencies().stream()
            .flatMap(iri -> catalog.findProfile(iri).stream())
            .distinct()
            .sorted()
            .toList();
    for (var need : direct) {
      if (!own.isEmpty() && found.stream().noneMatch(item -> item.profile().equals(need))) {
        add(
            Code.DEPENDENCY_WITHOUT_EVIDENCE,
            "The description contains the profile "
                + need
                + ", but no shapes use a name that only this profile has.");
      }
      if (catalog.closure(List.of(need)).contains(name)) {
        add(Code.DEPENDENCY_CYCLE, "The profiles " + name + " and " + need + " need each other.");
      }
    }
  }

  private static String localName(String iri) {
    return iri.substring(Math.max(iri.lastIndexOf('#'), iri.lastIndexOf('/')) + 1);
  }
}
