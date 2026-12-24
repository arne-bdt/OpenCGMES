/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package de.soptim.opencgmes.cimxml;

import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;

/**
 * Vocabulary for CIMXML header information in RDF.
 *
 * <p>There are two kinds of headers: the header of IEC 61970-552 ({@code md:FullModel} and
 * {@code dm:DifferenceModel}), and the header of the ENTSO-E metadata specification for datasets
 * ({@code dcat:Dataset} and {@code dcatcim:DifferenceSet}).
 */
public final class CimHeaderVocabulary {

  public static final String NS_MD = "http://iec.ch/TC57/61970-552/ModelDescription/1#";
  public static final String NS_DM = "http://iec.ch/TC57/61970-552/DifferenceModel/1#";
  public static final String CLASSNAME_FULL_MODEL = "FullModel";
  public static final String CLASSNAME_DIFFERENCE_MODEL = "DifferenceModel";
  public static final String TAG_NAME_FORWARD_DIFFERENCES = "forwardDifferences";
  public static final String TAG_NAME_REVERSE_DIFFERENCES = "reverseDifferences";
  public static final String TAG_NAME_PRECONDITIONS = "preconditions";

  public static final Node PREDICATE_PROFILE = NodeFactory.createURI(NS_MD + "Model.profile");
  public static final Node PREDICATE_SUPERSEDES = NodeFactory.createURI(NS_MD + "Model.Supersedes");
  public static final Node PREDICATE_DEPENDENT_ON
      = NodeFactory.createURI(NS_MD + "Model.DependentOn");

  public static final String FULL_MODEL_URI = NS_MD + CLASSNAME_FULL_MODEL;
  public static final Node TYPE_FULL_MODEL = NodeFactory.createURI(FULL_MODEL_URI);
  public static final String TYPE_DIFFERENCE_MODEL_URI = NS_DM + CLASSNAME_DIFFERENCE_MODEL;
  public static final Node TYPE_DIFFERENCE_MODEL = NodeFactory.createURI(TYPE_DIFFERENCE_MODEL_URI);
  public static final String GRAPH_FORWARD_DIFFERENCES_URI = NS_DM + TAG_NAME_FORWARD_DIFFERENCES;
  public static final Node GRAPH_FORWARD_DIFFERENCES
      = NodeFactory.createURI(GRAPH_FORWARD_DIFFERENCES_URI);
  public static final String GRAPH_REVERSE_DIFFERENCES_URI = NS_DM + TAG_NAME_REVERSE_DIFFERENCES;
  public static final Node GRAPH_REVERSE_DIFFERENCES
      = NodeFactory.createURI(GRAPH_REVERSE_DIFFERENCES_URI);
  public static final String GRAPH_PRECONDITIONS_URI = NS_DM + TAG_NAME_PRECONDITIONS;
  public static final Node GRAPH_PRECONDITIONS = NodeFactory.createURI(GRAPH_PRECONDITIONS_URI);

  public static final String NS_DCAT = "http://www.w3.org/ns/dcat#";
  public static final String NS_DCTERMS = "http://purl.org/dc/terms/";
  public static final String NS_DCATCIM = "https://cim4.eu/ns/dcatcim#";
  public static final String CLASSNAME_DATASET = "Dataset";
  public static final String CLASSNAME_DIFFERENCE_SET = "DifferenceSet";

  public static final Node TYPE_DATASET = NodeFactory.createURI(NS_DCAT + CLASSNAME_DATASET);
  public static final Node TYPE_DIFFERENCE_SET
      = NodeFactory.createURI(NS_DCATCIM + CLASSNAME_DIFFERENCE_SET);

  /** Counterpart of {@link #PREDICATE_PROFILE}. */
  public static final Node PREDICATE_CONFORMS_TO
      = NodeFactory.createURI(NS_DCTERMS + "conformsTo");
  /** Counterpart of {@link #PREDICATE_SUPERSEDES}: the previous dataset in the version chain. */
  public static final Node PREDICATE_PREVIOUS_VERSION
      = NodeFactory.createURI(NS_DCAT + "previousVersion");
  /** Counterpart of {@link #PREDICATE_SUPERSEDES}: a dataset that is no longer valid. */
  public static final Node PREDICATE_REPLACES = NodeFactory.createURI(NS_DCTERMS + "replaces");
  /** Counterpart of {@link #PREDICATE_DEPENDENT_ON}. */
  public static final Node PREDICATE_REQUIRES = NodeFactory.createURI(NS_DCTERMS + "requires");

  private CimHeaderVocabulary() {
    // prevent instantiation
  }
}
