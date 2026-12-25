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

import java.util.Objects;
import org.apache.jena.graph.Graph;

/**
 * The content of one SHACL file, an input of {@link ProfCatalog}.
 *
 * @param id an identifier that is unique in the catalog, for example the name of a named graph. It
 *     must be an IRI, because a generated description uses it if the file has no {@code
 *     owl:versionIRI}.
 * @param name a name for people. It can also match the name of the file in a description.
 * @param fileName the name of the file, or {@code null} if it is not known
 * @param graph the shapes
 */
public record ShapesGraph(String id, String name, String fileName, Graph graph) {

  /** Requires all components without the file name. */
  public ShapesGraph {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(graph, "graph");
  }
}
