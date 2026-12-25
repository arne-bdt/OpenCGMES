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

import java.util.Locale;

/** The purpose of a file that belongs to a profile, from the DX-PROF role vocabulary. */
public enum ProfRole {

  /** The RDFS file with the classes and properties. */
  VOCABULARY,

  /** Shapes that need only the data of their own profile. */
  CONSTRAINTS,

  /** Shapes that also need the data of other profiles. */
  VALIDATION,

  /** Each other role, or no role. */
  OTHER;

  private static final String NAMESPACE = ProfProfile.NS_PROF + "role/";

  /**
   * Finds the role for an IRI. Only the last part of the IRI is compared, without regard to case.
   *
   * @param iri the value of {@code prof:hasRole}, or {@code null}
   */
  public static ProfRole of(String iri) {
    var name = iri == null ? "" : ProfProfile.lastPart(iri);
    for (var role : values()) {
      if (role.name().equalsIgnoreCase(name)) {
        return role;
      }
    }
    return OTHER;
  }

  /** The IRI for {@code prof:hasRole}. */
  public String iri() {
    return NAMESPACE + name().toLowerCase(Locale.ROOT);
  }
}
