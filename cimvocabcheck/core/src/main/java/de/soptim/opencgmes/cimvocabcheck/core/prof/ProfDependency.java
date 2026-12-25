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

import java.util.List;

/**
 * A profile that some shapes need, and the terms that are the evidence.
 *
 * @param profile the short name of the necessary profile
 * @param kind why it is necessary
 * @param terms IRIs of classes and properties, at most {@value #MAX_TERMS}
 */
public record ProfDependency(String profile, Kind kind, List<String> terms) {

  /** The highest number of terms that one dependency lists. */
  public static final int MAX_TERMS = 20;

  /** Why a profile is necessary. */
  public enum Kind {
    /** The shapes use a term that only the other profile declares. Its data is also necessary. */
    VOCABULARY,
    /** The other profile declares the subclasses of a class that the shapes select. */
    HIERARCHY
  }

  /** Copies the list. */
  public ProfDependency {
    terms = List.copyOf(terms);
  }
}
