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

/**
 * A problem in the description of a profile.
 *
 * @param code the type of the problem
 * @param message an explanation with the names that it applies to
 */
public record ProfFinding(Code code, String message) {

  /** How important a finding is. */
  public enum Severity {
    ERROR,
    WARNING,
    INFO
  }

  /** The types of problems. The identifiers are stable. */
  public enum Code {
    /** The description and the schema have different versions. */
    VERSION_MISMATCH("PROF-001", Severity.ERROR),
    /** No SHACL file matches a resource of the description. */
    SHAPES_NOT_FOUND("PROF-002", Severity.WARNING),
    /** There is no schema for a necessary profile. */
    PROFILE_NOT_FOUND("PROF-004", Severity.ERROR),
    /** The shapes use terms of a profile that the description does not name. */
    MISSING_DEPENDENCY("PROF-010", Severity.WARNING),
    /** A profile that the description does not name supplies necessary subclasses. */
    MISSING_HIERARCHY("PROF-011", Severity.WARNING),
    /** No shapes use a term of a profile that the description names. */
    DEPENDENCY_WITHOUT_EVIDENCE("PROF-012", Severity.INFO),
    /** Two profiles need each other. */
    DEPENDENCY_CYCLE("PROF-013", Severity.WARNING),
    /** The description contains shapes whose IRI names a different profile. */
    SHAPES_OF_OTHER_PROFILE("PROF-014", Severity.INFO);

    private final String id;
    private final Severity severity;

    Code(String id, Severity severity) {
      this.id = id;
      this.severity = severity;
    }

    /** The stable identifier, for example {@code PROF-010}. */
    public String id() {
      return id;
    }

    /** The importance of this type. */
    public Severity severity() {
      return severity;
    }
  }
}
