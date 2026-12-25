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

import de.soptim.opencgmes.cimxml.prof.ProfResource;
import de.soptim.opencgmes.cimxml.prof.ProfRole;
import java.util.List;

/**
 * What the catalog knows about one SHACL file.
 *
 * @param id the identifier from {@link ShapesGraph#id()}
 * @param name the name from {@link ShapesGraph#name()}
 * @param fileName the name from {@link ShapesGraph#fileName()}, or {@code null}
 * @param versionIris the values of {@code owl:versionIRI}
 * @param profiles the short names of the profiles that the shapes belong to. If it is empty, the
 *     shapes belong to the data of all profiles together.
 * @param role the role in the description, or the role that the analysis found
 * @param listed whether a description contains the file
 * @param dependencies the other profiles whose terms the shapes use
 * @param usesHeader whether the shapes examine the headers of models
 * @param unknownTerms the terms of a known namespace that no schema declares
 */
public record ShapesInfo(
    String id,
    String name,
    String fileName,
    List<String> versionIris,
    List<String> profiles,
    ProfRole role,
    boolean listed,
    List<ProfDependency> dependencies,
    boolean usesHeader,
    List<String> unknownTerms) {

  /** Copies the lists. */
  public ShapesInfo {
    versionIris = List.copyOf(versionIris);
    profiles = List.copyOf(profiles);
    dependencies = List.copyOf(dependencies);
    unknownTerms = List.copyOf(unknownTerms);
  }

  /** Tests whether a resource of a description means these shapes. */
  boolean isMeantBy(ProfResource resource) {
    return versionIris.contains(resource.iri())
        || resource.iri().equals(id)
        || resource.fileName() != null
            && (resource.fileName().equals(fileName)
                || withoutEnding(resource.fileName()).equals(name));
  }

  private static String withoutEnding(String fileName) {
    return fileName.replaceFirst("\\.[a-z]+$", "").replaceFirst("(?i)[-_.]SHACL$", "");
  }
}
