/*
 * Copyright (C) 2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.schotspot.result;

import com.helger.annotation.concurrent.Immutable;

/**
 * Constants of the result format: the format version and all JSON names. Readers and writers use
 * only these constants.
 *
 * @author Philip Helger
 */
@Immutable
public final class CSchotspotResult
{
  /** The current version of the JSON format */
  public static final int FORMAT_VERSION = 1;

  public static final String FORMAT_VERSION_NAME = "formatVersion";
  public static final String TOOL_VERSION = "toolVersion";
  public static final String STARTED_AT = "startedAt";
  public static final String SCHEMATRON = "schematron";
  public static final String PATH = "path";
  public static final String SHA256 = "sha256";
  public static final String QUERY_BINDING = "queryBinding";
  public static final String DOCUMENTS = "documents";
  public static final String ENVIRONMENT = "environment";
  public static final String SETTINGS = "settings";
  public static final String BENCHMARK = "benchmark";
  public static final String PROFILES = "profiles";
  public static final String FIDELITY = "fidelity";
  public static final String PROFILER_LIMITATIONS = "profilerLimitations";
  public static final String NOTES = "notes";
  /** Derived, written for convenience and ignored by the reader (as all statistics) */
  public static final String WARNINGS = "warnings";

  public static final String NAME = "name";
  public static final String SIZE_BYTES = "sizeBytes";

  public static final String ID = "id";
  public static final String DISPLAY_NAME = "displayName";
  public static final String STYLE = "style";
  public static final String PROCESSOR = "processor";
  public static final String TARGET = "target";

  public static final String JAVA_VERSION = "javaVersion";
  public static final String JAVA_VENDOR = "javaVendor";
  public static final String VM_NAME = "vmName";
  public static final String OS_NAME = "osName";
  public static final String OS_VERSION = "osVersion";
  public static final String OS_ARCH = "osArch";
  public static final String AVAILABLE_PROCESSORS = "availableProcessors";
  public static final String FORK_JVM_ARGS = "forkJvmArgs";
  public static final String LIBRARY_VERSIONS = "libraryVersions";

  public static final String STYLE_IDS = "styles";
  public static final String PROCESSOR_IDS = "processors";
  public static final String QUICK = "quick";
  public static final String BENCHMARK_ENABLED = "benchmarkEnabled";
  public static final String PROFILE_ENABLED = "profileEnabled";
  public static final String FORKS = "forks";
  public static final String WARMUP_ITERATIONS = "warmupIterations";
  public static final String MAX_WARMUP_ITERATIONS = "maxWarmupIterations";
  public static final String MEASUREMENT_ITERATIONS = "measurementIterations";
  public static final String ITERATION_MILLIS = "iterationMillis";
  public static final String STEADY_STATE_THRESHOLD = "steadyStateThreshold";
  public static final String GC_BETWEEN_ITERATIONS = "gcBetweenIterations";
  public static final String FORK_JVM = "forkJvm";
  public static final String PROFILE_WARMUP_MILLIS = "profileWarmupMillis";
  public static final String PROFILE_ROUNDS = "profileRounds";

  public static final String RANKING = "ranking";
  public static final String TARGETS = "targets";
  public static final String SUMMARY = "summary";

  public static final String FORK_INDEX = "forkIndex";
  public static final String ERROR = "error";
  public static final String SETUP_NANOS = "setupNanos";
  public static final String FIRST_PASS_NANOS = "firstPassNanos";
  public static final String WARMUP_STEADY = "warmupSteady";
  public static final String OUTPUT_STABLE = "outputStable";
  public static final String ITERATIONS = "iterations";

  public static final String PASSES = "passes";
  public static final String NANOS_PER_PASS = "nanosPerPass";
  public static final String ALLOCATED_BYTES_PER_PASS = "allocatedBytesPerPass";
  public static final String GC_COUNT = "gcCount";
  public static final String GC_MILLIS = "gcMillis";
  public static final String DOCUMENT_NANOS_PER_PASS = "documentNanosPerPass";

  public static final String DIGEST = "digest";
  public static final String RESULT_IDS = "resultIDs";
  public static final String FIRED_RULE_COUNT = "firedRuleCount";

  public static final String MEASURED = "measured";
  public static final String PASS_NANOS = "passNanos";
  public static final String FORK_SPREAD = "forkSpread";
  public static final String MEASUREMENT_DRIFT = "measurementDrift";
  public static final String GC_TIME_SHARE = "gcTimeShare";
  public static final String NANOS = "nanos";
  public static final String COUNT = "count";
  public static final String MEDIAN = "median";
  public static final String CI_LOW = "ciLow";
  public static final String CI_HIGH = "ciHigh";
  public static final String CI_CONFIDENCE = "ciConfidence";
  public static final String MEAN = "mean";
  public static final String STD_DEV = "stdDev";
  public static final String MAD = "mad";
  public static final String MIN = "min";
  public static final String MAX = "max";

  public static final String MEASURED_ROUNDS = "measuredRounds";
  public static final String ATTRIBUTES_VISITED = "attributesVisited";
  public static final String ALLOCATION_MEASURED = "allocationMeasured";
  public static final String TOTAL_STEPS = "totalSteps";
  public static final String TOTAL_NANOS = "totalNanos";
  public static final String TOTAL_EVALUATIONS = "totalEvaluations";
  public static final String EXPRESSIONS = "expressions";
  public static final String KEY = "key";
  public static final String KIND = "kind";
  public static final String PATTERN = "pattern";
  public static final String RULE = "rule";
  public static final String INDEX_IN_RULE = "indexInRule";
  public static final String ASSERT_ID = "assertID";
  public static final String EXPRESSION = "expression";
  public static final String EVALUATIONS = "evaluations";
  public static final String STEPS = "steps";
  public static final String ALLOCATED_BYTES = "allocatedBytes";
  public static final String TRUE_COUNT = "trueCount";
  public static final String DETERMINISTIC = "deterministic";
  public static final String DOCUMENT = "document";
  public static final String FIRED_RESULTS = "firedResults";

  public static final String REFERENCE_TARGET = "referenceTarget";
  public static final String FAITHFUL = "faithful";
  public static final String EQUAL = "equal";
  public static final String MISSING_IN_PROFILE = "missingInProfile";
  public static final String EXTRA_IN_PROFILE = "extraInProfile";
  public static final String NOTE = "note";

  public static final String BASELINE_STARTED_AT = "baselineStartedAt";
  public static final String CURRENT_STARTED_AT = "currentStartedAt";
  public static final String REGRESSION = "regression";
  public static final String COMPARABILITY_NOTES = "comparabilityNotes";
  public static final String OUTPUT_CHANGES = "outputChanges";
  public static final String BASELINE_PASS_NANOS = "baselinePassNanos";
  public static final String CURRENT_PASS_NANOS = "currentPassNanos";
  public static final String RELATIVE_CHANGE = "relativeChange";
  public static final String VERDICT = "verdict";
  public static final String BASELINE_STEPS = "baselineSteps";
  public static final String CURRENT_STEPS = "currentSteps";
  public static final String BASELINE_TOTAL_STEPS = "baselineTotalSteps";
  public static final String CURRENT_TOTAL_STEPS = "currentTotalSteps";
  public static final String CHANGED_EXPRESSIONS = "changedExpressions";

  private CSchotspotResult ()
  {}
}
