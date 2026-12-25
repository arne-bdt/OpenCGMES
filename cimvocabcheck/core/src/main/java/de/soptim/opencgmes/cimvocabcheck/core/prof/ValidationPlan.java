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
 * Which data and which schemas each SHACL file needs. This type does not execute a validation.
 *
 * @param runs the validations
 * @param skipped the SHACL files that do not apply to the data
 */
public record ValidationPlan(List<Run> runs, List<Skipped> skipped) {

  /** Copies the lists. */
  public ValidationPlan {
    runs = List.copyOf(runs);
    skipped = List.copyOf(skipped);
  }

  /**
   * One validation.
   *
   * @param shapes the SHACL file
   * @param graphs the names of the graphs whose union is the data
   * @param schemas the short names of the schemas that supply the subclasses. Add their {@code
   *     rdfs:subClassOf} statements to the data, see {@link ProfCatalog#subclassStatements}.
   * @param missing the short names of the necessary profiles without data
   */
  public record Run(
      ShapesInfo shapes, List<String> graphs, List<String> schemas, List<String> missing) {

    /** Copies the lists. */
    public Run {
      graphs = List.copyOf(graphs);
      schemas = List.copyOf(schemas);
      missing = List.copyOf(missing);
    }
  }

  /**
   * A SHACL file that does not apply.
   *
   * @param shapes the SHACL file
   * @param reason the reason
   */
  public record Skipped(ShapesInfo shapes, Reason reason) {}

  /** Why a SHACL file does not apply to the data. */
  public enum Reason {
    /** The shapes are for data without the result of a power flow. */
    DATA_IS_SOLVED,
    /** The shapes need the result of a power flow. */
    DATA_IS_NOT_SOLVED,
    /** There is no data of the profiles that the shapes belong to. */
    NO_DATA
  }
}
