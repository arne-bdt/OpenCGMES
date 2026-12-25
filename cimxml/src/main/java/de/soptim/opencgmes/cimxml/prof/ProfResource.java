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

import java.util.Objects;

/**
 * One file of a profile, a {@code prof:ResourceDescriptor}.
 *
 * @param iri      the identifier. ENTSO-E uses the {@code owl:versionIRI} of a SHACL file.
 * @param role     the purpose of the file
 * @param fileName the name from {@code prof:hasArtifact} without a path, or {@code null}
 * @param label    a name for people ({@code rdfs:label}), or {@code null}
 */
public record ProfResource(String iri, ProfRole role, String fileName, String label) {

  /** Requires an identifier and a role. */
  public ProfResource {
    Objects.requireNonNull(iri, "iri");
    Objects.requireNonNull(role, "role");
  }
}
