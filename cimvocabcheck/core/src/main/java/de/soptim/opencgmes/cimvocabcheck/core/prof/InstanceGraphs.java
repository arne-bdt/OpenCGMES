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

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The data that a validation can use. The names are identifiers of the caller, for example names of
 * named graphs. The catalog does not read the graphs.
 *
 * @param byProfile for each short name of a profile, the names of the graphs with its data
 * @param headers the names of the graphs with the headers of the models
 * @param shared the names of graphs that all models can refer to, for example boundaries
 * @param solved whether the data contains the result of a power flow
 */
public record InstanceGraphs(
    Map<String, Set<String>> byProfile, Set<String> headers, Set<String> shared, boolean solved) {

  /** Copies the collections. */
  public InstanceGraphs {
    var copy = new TreeMap<String, Set<String>>();
    byProfile.forEach((profile, names) -> copy.put(profile, Set.copyOf(names)));
    byProfile = Map.copyOf(copy);
    headers = Set.copyOf(headers);
    shared = Set.copyOf(shared);
  }

  Set<String> of(String profile) {
    return byProfile.getOrDefault(profile, Set.of());
  }
}
