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
package com.helger.schotspot.result.json;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.CGlobal;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.state.ESuccess;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.io.file.SimpleFileIO;
import com.helger.json.IJson;
import com.helger.json.IJsonArray;
import com.helger.json.IJsonObject;
import com.helger.json.JsonArray;
import com.helger.json.JsonObject;
import com.helger.json.serialize.JsonReader;
import com.helger.json.serialize.JsonWriterSettings;
import com.helger.schotspot.result.CSchotspotResult;
import com.helger.schotspot.result.analysis.ResultAnalyzer;
import com.helger.schotspot.result.model.BenchmarkResult;
import com.helger.schotspot.result.model.DocumentInfo;
import com.helger.schotspot.result.model.DocumentProfile;
import com.helger.schotspot.result.model.EExpressionKind;
import com.helger.schotspot.result.model.EnvironmentInfo;
import com.helger.schotspot.result.model.ExpressionProfile;
import com.helger.schotspot.result.model.ExpressionRef;
import com.helger.schotspot.result.model.FidelityResult;
import com.helger.schotspot.result.model.FidelityResult.DocumentFidelity;
import com.helger.schotspot.result.model.ForkResult;
import com.helger.schotspot.result.model.HotspotRunResult;
import com.helger.schotspot.result.model.IterationResult;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.result.model.ResultProcessor;
import com.helger.schotspot.result.model.ResultStyle;
import com.helger.schotspot.result.model.ResultTarget;
import com.helger.schotspot.result.model.RunSettingsInfo;
import com.helger.schotspot.result.model.SvrlSummary;
import com.helger.schotspot.result.model.TargetBenchmarkResult;
import com.helger.schotspot.result.stats.SampleStatistics;

/**
 * The JSON codec of a {@link HotspotRunResult}. The JSON contains the raw measurements (every
 * iteration of every fork) and, for readers that do not want to compute them, the derived
 * statistics (<code>summary</code> objects) and warnings. Reading a result back uses only the raw
 * data, so all derived values are recomputed the same way.
 * <p>
 * All times are nanoseconds, all sizes bytes. All names are in {@link CSchotspotResult}. The format
 * carries a <code>formatVersion</code>; the reader rejects versions it does not know.
 *
 * @author Philip Helger
 */
@Immutable
public final class HotspotResultJson
{
  private HotspotResultJson ()
  {}

  @NonNull
  private static <T> T _notNull (@Nullable final T aValue, @NonNull final String sWhat)
  {
    if (aValue == null)
      throw new IllegalArgumentException ("Invalid result: unknown or missing " + sWhat);
    return aValue;
  }

  @NonNull
  private static String _getString (@NonNull final IJsonObject aObj, @NonNull final String sKey)
  {
    return _notNull (aObj.getAsString (sKey), "'" + sKey + "'");
  }

  @NonNull
  private static IJsonObject _getObject (@NonNull final IJsonObject aObj, @NonNull final String sKey)
  {
    return _notNull (aObj.getAsObject (sKey), "'" + sKey + "'");
  }

  @NonNull
  private static ICommonsList <IJsonObject> _getObjects (@NonNull final IJsonObject aObj, @NonNull final String sKey)
  {
    final ICommonsList <IJsonObject> ret = new CommonsArrayList <> ();
    final IJsonArray aArray = aObj.getAsArray (sKey);
    if (aArray != null)
      for (final IJsonObject aChild : aArray.iteratorObjects ())
        ret.add (aChild);
    return ret;
  }

  private static long @NonNull [] _readLongArray (@Nullable final IJsonArray aArray)
  {
    if (aArray == null)
      return CGlobal.EMPTY_LONG_ARRAY;

    final long [] ret = new long [aArray.size ()];
    for (int i = 0; i < ret.length; ++i)
      ret[i] = aArray.getValueAtIndex (i).getAsLong ();
    return ret;
  }

  /**
   * @param aArray
   *        A JSON array of strings. May be <code>null</code>.
   * @return The strings. Never <code>null</code>.
   */
  @NonNull
  public static ICommonsList <String> readStringArray (@Nullable final IJsonArray aArray)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    if (aArray != null)
      for (int i = 0; i < aArray.size (); ++i)
        ret.add (aArray.getValueAtIndex (i).getAsString ());
    return ret;
  }

  /**
   * @param aJson
   *        Any JSON. May be <code>null</code>.
   * @return The JSON as object, or <code>null</code> if it is no object.
   */
  @Nullable
  public static IJsonObject getAsObjectOrNull (@Nullable final IJson aJson)
  {
    return aJson != null && aJson.isObject () ? aJson.getAsObject () : null;
  }

  /**
   * @param aFile
   *        A UTF-8 JSON file. May not be <code>null</code>.
   * @return The JSON object in the file, or <code>null</code> if the file is missing or empty or
   *         contains no JSON object.
   */
  @Nullable
  public static IJsonObject readObjectFromFile (@NonNull final File aFile)
  {
    ValueEnforcer.notNull (aFile, "File");

    if (!aFile.isFile () || aFile.length () == 0)
      return null;
    try (final JsonReader.JsonBuilder aBuilder = JsonReader.builder ().source (aFile, StandardCharsets.UTF_8))
    {
      return getAsObjectOrNull (aBuilder.read ());
    }
  }

  @NonNull
  private static IJsonObject _getStyle (@NonNull final ResultStyle aStyle)
  {
    return new JsonObject ().add (CSchotspotResult.ID, aStyle.id ())
                            .add (CSchotspotResult.DISPLAY_NAME, aStyle.displayName ());
  }

  @NonNull
  private static ResultStyle _readStyle (@NonNull final IJsonObject aObj)
  {
    return new ResultStyle (_getString (aObj, CSchotspotResult.ID), _getString (aObj, CSchotspotResult.DISPLAY_NAME));
  }

  /**
   * @param aTarget
   *        The target. May not be <code>null</code>.
   * @return Its JSON form. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final ResultTarget aTarget)
  {
    ValueEnforcer.notNull (aTarget, "Target");

    return new JsonObject ().add (CSchotspotResult.ID, aTarget.getID ())
                            .add (CSchotspotResult.STYLE, _getStyle (aTarget.style ()))
                            .add (CSchotspotResult.PROCESSOR,
                                  new JsonObject ().add (CSchotspotResult.ID, aTarget.processor ().id ())
                                                   .add (CSchotspotResult.DISPLAY_NAME,
                                                         aTarget.processor ().displayName ()));
  }

  /**
   * @param aObj
   *        The JSON form. May not be <code>null</code>.
   * @return The target. Never <code>null</code>.
   */
  @NonNull
  public static ResultTarget readTarget (@NonNull final IJsonObject aObj)
  {
    ValueEnforcer.notNull (aObj, "Object");

    final IJsonObject aProcessor = _getObject (aObj, CSchotspotResult.PROCESSOR);
    return new ResultTarget (_readStyle (_getObject (aObj, CSchotspotResult.STYLE)),
                             new ResultProcessor (_getString (aProcessor, CSchotspotResult.ID),
                                                  _getString (aProcessor, CSchotspotResult.DISPLAY_NAME)));
  }

  @NonNull
  private static IJsonObject _getIteration (@NonNull final IterationResult aIteration)
  {
    return new JsonObject ().add (CSchotspotResult.PASSES, aIteration.passes ())
                            .add (CSchotspotResult.NANOS_PER_PASS, aIteration.nanosPerPass ())
                            .add (CSchotspotResult.ALLOCATED_BYTES_PER_PASS, aIteration.allocatedBytesPerPass ())
                            .add (CSchotspotResult.GC_COUNT, aIteration.gcCount ())
                            .add (CSchotspotResult.GC_MILLIS, aIteration.gcMillis ())
                            .add (CSchotspotResult.DOCUMENT_NANOS_PER_PASS,
                                  new JsonArray ().addAll (aIteration.documentNanosPerPass ()));
  }

  @NonNull
  private static ICommonsList <IterationResult> _readIterations (@NonNull final IJsonObject aObj,
                                                                 @NonNull final String sKey)
  {
    final ICommonsList <IterationResult> ret = new CommonsArrayList <> ();
    for (final IJsonObject aIteration : _getObjects (aObj, sKey))
      ret.add (new IterationResult (aIteration.getAsInt (CSchotspotResult.PASSES, 1),
                                    aIteration.getAsLong (CSchotspotResult.NANOS_PER_PASS, 0),
                                    aIteration.getAsLong (CSchotspotResult.ALLOCATED_BYTES_PER_PASS, -1),
                                    aIteration.getAsLong (CSchotspotResult.GC_COUNT, 0),
                                    aIteration.getAsLong (CSchotspotResult.GC_MILLIS, 0),
                                    _readLongArray (aIteration.getAsArray (CSchotspotResult.DOCUMENT_NANOS_PER_PASS))));
    return ret;
  }

  /**
   * @param aSummary
   *        The output summary. May not be <code>null</code>.
   * @return Its JSON form. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final SvrlSummary aSummary)
  {
    ValueEnforcer.notNull (aSummary, "Summary");

    return new JsonObject ().addIfNotNull (CSchotspotResult.DIGEST, aSummary.digest ())
                            .add (CSchotspotResult.RESULT_IDS, new JsonArray ().addAll (aSummary.resultIDs ()))
                            .add (CSchotspotResult.FIRED_RULE_COUNT, aSummary.firedRuleCount ())
                            .addIfNotNull (CSchotspotResult.ERROR, aSummary.errorMessage ());
  }

  @NonNull
  private static SvrlSummary _readSummary (@NonNull final IJsonObject aObj)
  {
    return new SvrlSummary (aObj.getAsString (CSchotspotResult.DIGEST),
                            readStringArray (aObj.getAsArray (CSchotspotResult.RESULT_IDS)),
                            aObj.getAsInt (CSchotspotResult.FIRED_RULE_COUNT, 0),
                            aObj.getAsString (CSchotspotResult.ERROR));
  }

  /**
   * @param aResult
   *        The fork result. May not be <code>null</code>.
   * @return Its JSON form. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final ForkResult aResult)
  {
    ValueEnforcer.notNull (aResult, "Result");

    final IJsonArray aWarmup = new JsonArray ();
    for (final IterationResult aIteration : aResult.warmupIterations ())
      aWarmup.add (_getIteration (aIteration));
    final IJsonArray aIterations = new JsonArray ();
    for (final IterationResult aIteration : aResult.iterations ())
      aIterations.add (_getIteration (aIteration));
    final IJsonArray aDocuments = new JsonArray ();
    for (final SvrlSummary aSummary : aResult.documents ())
      aDocuments.add (getAsJson (aSummary));
    return new JsonObject ().add (CSchotspotResult.TARGET, getAsJson (aResult.target ()))
                            .add (CSchotspotResult.FORK_INDEX, aResult.forkIndex ())
                            .addIfNotNull (CSchotspotResult.ERROR, aResult.errorMessage ())
                            .add (CSchotspotResult.SETUP_NANOS, aResult.setupNanos ())
                            .add (CSchotspotResult.FIRST_PASS_NANOS, aResult.firstPassNanos ())
                            .add (CSchotspotResult.WARMUP_STEADY, aResult.warmupSteady ())
                            .add (CSchotspotResult.OUTPUT_STABLE, aResult.outputStable ())
                            .add (CSchotspotResult.WARMUP_ITERATIONS, aWarmup)
                            .add (CSchotspotResult.ITERATIONS, aIterations)
                            .add (CSchotspotResult.DOCUMENTS, aDocuments);
  }

  /**
   * @param aObj
   *        The JSON form. May not be <code>null</code>.
   * @return The fork result. Never <code>null</code>.
   */
  @NonNull
  public static ForkResult readForkResult (@NonNull final IJsonObject aObj)
  {
    ValueEnforcer.notNull (aObj, "Object");

    final ICommonsList <SvrlSummary> aDocuments = new CommonsArrayList <> ();
    for (final IJsonObject aDoc : _getObjects (aObj, CSchotspotResult.DOCUMENTS))
      aDocuments.add (_readSummary (aDoc));
    return new ForkResult (readTarget (_getObject (aObj, CSchotspotResult.TARGET)),
                           aObj.getAsInt (CSchotspotResult.FORK_INDEX, 0),
                           aObj.getAsString (CSchotspotResult.ERROR),
                           aObj.getAsLong (CSchotspotResult.SETUP_NANOS, 0),
                           aObj.getAsLong (CSchotspotResult.FIRST_PASS_NANOS, 0),
                           _readIterations (aObj, CSchotspotResult.WARMUP_ITERATIONS),
                           aObj.getAsBoolean (CSchotspotResult.WARMUP_STEADY, false),
                           _readIterations (aObj, CSchotspotResult.ITERATIONS),
                           aDocuments,
                           aObj.getAsBoolean (CSchotspotResult.OUTPUT_STABLE, false));
  }

  @NonNull
  private static IJsonObject _getStatistics (@NonNull final SampleStatistics aStats)
  {
    return new JsonObject ().add (CSchotspotResult.COUNT, aStats.count ())
                            .add (CSchotspotResult.MEDIAN, aStats.median ())
                            .add (CSchotspotResult.CI_LOW, aStats.ciLow ())
                            .add (CSchotspotResult.CI_HIGH, aStats.ciHigh ())
                            .add (CSchotspotResult.CI_CONFIDENCE, aStats.ciConfidence ())
                            .add (CSchotspotResult.MEAN, aStats.mean ())
                            .add (CSchotspotResult.STD_DEV, aStats.stdDev ())
                            .add (CSchotspotResult.MAD, aStats.mad ())
                            .add (CSchotspotResult.MIN, aStats.min ())
                            .add (CSchotspotResult.MAX, aStats.max ());
  }

  @NonNull
  private static IJsonObject _getTargetSummary (@NonNull final TargetBenchmarkResult aTarget,
                                                @NonNull final ICommonsList <DocumentInfo> aDocuments)
  {
    final IJsonObject ret = new JsonObject ();
    if (!aTarget.hasMeasurements ())
      return ret.add (CSchotspotResult.MEASURED, false);

    final IJsonArray aDocs = new JsonArray ();
    for (int i = 0; i < aDocuments.size (); ++i)
      aDocs.add (new JsonObject ().add (CSchotspotResult.NAME, aDocuments.get (i).name ())
                                  .add (CSchotspotResult.NANOS, _getStatistics (aTarget.getDocumentStatistics (i))));
    return ret.add (CSchotspotResult.MEASURED, true)
              .add (CSchotspotResult.PASS_NANOS, _getStatistics (aTarget.getPassStatistics ()))
              .add (CSchotspotResult.SETUP_NANOS, _getStatistics (aTarget.getSetupStatistics ()))
              .add (CSchotspotResult.FIRST_PASS_NANOS, _getStatistics (aTarget.getFirstPassStatistics ()))
              .add (CSchotspotResult.ALLOCATED_BYTES_PER_PASS, _getStatistics (aTarget.getAllocationStatistics ()))
              .add (CSchotspotResult.FORK_SPREAD, aTarget.getForkSpread ())
              .add (CSchotspotResult.MEASUREMENT_DRIFT, aTarget.getMaxMeasurementDrift ())
              .add (CSchotspotResult.GC_TIME_SHARE, aTarget.getGcTimeShare ())
              .add (CSchotspotResult.WARMUP_STEADY, aTarget.isWarmupSteadyInAllForks ())
              .add (CSchotspotResult.OUTPUT_STABLE, aTarget.isOutputStable ())
              .add (CSchotspotResult.DOCUMENTS, aDocs);
  }

  @NonNull
  private static IJsonObject _getBenchmark (@NonNull final BenchmarkResult aBenchmark,
                                            @NonNull final ICommonsList <DocumentInfo> aDocuments)
  {
    final IJsonArray aTargets = new JsonArray ();
    for (final TargetBenchmarkResult aTarget : aBenchmark.targets ())
    {
      final IJsonArray aForks = new JsonArray ();
      for (final ForkResult aFork : aTarget.forks ())
        aForks.add (getAsJson (aFork));
      aTargets.add (new JsonObject ().add (CSchotspotResult.TARGET, getAsJson (aTarget.target ()))
                                     .add (CSchotspotResult.SUMMARY, _getTargetSummary (aTarget, aDocuments))
                                     .add (CSchotspotResult.FORKS, aForks));
    }
    return new JsonObject ().add (CSchotspotResult.RANKING,
                                  new JsonArray ().addAll (aBenchmark.getRanking ().getAllMapped (x -> x.target ().getID ())))
                            .add (CSchotspotResult.TARGETS, aTargets);
  }

  @NonNull
  private static BenchmarkResult _readBenchmark (@NonNull final IJsonObject aObj)
  {
    final ICommonsList <TargetBenchmarkResult> aTargets = new CommonsArrayList <> ();
    for (final IJsonObject aTarget : _getObjects (aObj, CSchotspotResult.TARGETS))
    {
      final ICommonsList <ForkResult> aForks = new CommonsArrayList <> ();
      for (final IJsonObject aFork : _getObjects (aTarget, CSchotspotResult.FORKS))
        aForks.add (readForkResult (aFork));
      aTargets.add (new TargetBenchmarkResult (readTarget (_getObject (aTarget, CSchotspotResult.TARGET)), aForks));
    }
    return new BenchmarkResult (aTargets);
  }

  @NonNull
  private static IJsonObject _getProfile (@NonNull final ProfileResult aProfile)
  {
    final IJsonArray aExpressions = new JsonArray ();
    for (final ExpressionProfile aExpr : aProfile.expressions ())
    {
      final ExpressionRef aRef = aExpr.ref ();
      aExpressions.add (new JsonObject ().add (CSchotspotResult.KEY, aRef.getKey ())
                                         .add (CSchotspotResult.KIND, aRef.kind ().getID ())
                                         .add (CSchotspotResult.PATTERN, aRef.patternID ())
                                         .add (CSchotspotResult.RULE, aRef.ruleID ())
                                         .add (CSchotspotResult.INDEX_IN_RULE, aRef.indexInRule ())
                                         .addIfNotNull (CSchotspotResult.ASSERT_ID, aRef.assertID ())
                                         .add (CSchotspotResult.EXPRESSION, aRef.expression ())
                                         .add (CSchotspotResult.EVALUATIONS, aExpr.evaluations ())
                                         .add (CSchotspotResult.STEPS, aExpr.steps ())
                                         .add (CSchotspotResult.NANOS, aExpr.nanos ())
                                         .add (CSchotspotResult.ALLOCATED_BYTES, aExpr.allocatedBytes ())
                                         .add (CSchotspotResult.TRUE_COUNT, aExpr.trueCount ())
                                         .add (CSchotspotResult.DETERMINISTIC, aExpr.deterministic ())
                                         .addIfNotNull (CSchotspotResult.ERROR, aExpr.errorMessage ()));
    }
    final IJsonArray aDocs = new JsonArray ();
    for (final DocumentProfile aDoc : aProfile.documents ())
      aDocs.add (new JsonObject ().add (CSchotspotResult.DOCUMENT, aDoc.documentName ())
                                  .add (CSchotspotResult.NANOS, aDoc.nanos ())
                                  .add (CSchotspotResult.STEPS, aDoc.steps ())
                                  .add (CSchotspotResult.FIRED_RESULTS, new JsonArray ().addAll (aDoc.firedResults ()))
                                  .addIfNotNull (CSchotspotResult.ERROR, aDoc.errorMessage ()));
    return new JsonObject ().add (CSchotspotResult.STYLE, _getStyle (aProfile.style ()))
                            .add (CSchotspotResult.MEASURED_ROUNDS, aProfile.measuredRounds ())
                            .add (CSchotspotResult.ATTRIBUTES_VISITED, aProfile.attributesVisited ())
                            .add (CSchotspotResult.ALLOCATION_MEASURED, aProfile.allocationMeasured ())
                            .add (CSchotspotResult.TOTAL_STEPS, aProfile.getTotalSteps ())
                            .add (CSchotspotResult.TOTAL_NANOS, aProfile.getTotalNanos ())
                            .add (CSchotspotResult.TOTAL_EVALUATIONS, aProfile.getTotalEvaluations ())
                            .add (CSchotspotResult.EXPRESSIONS, aExpressions)
                            .add (CSchotspotResult.DOCUMENTS, aDocs);
  }

  @NonNull
  private static ProfileResult _readProfile (@NonNull final IJsonObject aObj)
  {
    final ICommonsList <ExpressionProfile> aExpressions = new CommonsArrayList <> ();
    for (final IJsonObject aExpr : _getObjects (aObj, CSchotspotResult.EXPRESSIONS))
    {
      final String sKind = _getString (aExpr, CSchotspotResult.KIND);
      final ExpressionRef aRef = new ExpressionRef (_notNull (EExpressionKind.getFromIDOrNull (sKind), "kind '" + sKind + "'"),
                                                    _getString (aExpr, CSchotspotResult.EXPRESSION),
                                                    _getString (aExpr, CSchotspotResult.PATTERN),
                                                    _getString (aExpr, CSchotspotResult.RULE),
                                                    aExpr.getAsInt (CSchotspotResult.INDEX_IN_RULE, 0),
                                                    aExpr.getAsString (CSchotspotResult.ASSERT_ID));
      aExpressions.add (new ExpressionProfile (aRef,
                                               aExpr.getAsLong (CSchotspotResult.EVALUATIONS, 0),
                                               aExpr.getAsLong (CSchotspotResult.STEPS, 0),
                                               aExpr.getAsLong (CSchotspotResult.NANOS, 0),
                                               aExpr.getAsLong (CSchotspotResult.ALLOCATED_BYTES, -1),
                                               aExpr.getAsLong (CSchotspotResult.TRUE_COUNT, 0),
                                               aExpr.getAsBoolean (CSchotspotResult.DETERMINISTIC, true),
                                               aExpr.getAsString (CSchotspotResult.ERROR)));
    }
    final ICommonsList <DocumentProfile> aDocs = new CommonsArrayList <> ();
    for (final IJsonObject aDoc : _getObjects (aObj, CSchotspotResult.DOCUMENTS))
      aDocs.add (new DocumentProfile (_getString (aDoc, CSchotspotResult.DOCUMENT),
                                      aDoc.getAsLong (CSchotspotResult.NANOS, 0),
                                      aDoc.getAsLong (CSchotspotResult.STEPS, 0),
                                      readStringArray (aDoc.getAsArray (CSchotspotResult.FIRED_RESULTS)),
                                      aDoc.getAsString (CSchotspotResult.ERROR)));
    return new ProfileResult (_readStyle (_getObject (aObj, CSchotspotResult.STYLE)),
                              aObj.getAsInt (CSchotspotResult.MEASURED_ROUNDS, 1),
                              aObj.getAsBoolean (CSchotspotResult.ATTRIBUTES_VISITED, false),
                              aObj.getAsBoolean (CSchotspotResult.ALLOCATION_MEASURED, false),
                              aExpressions,
                              aDocs);
  }

  @NonNull
  private static IJsonObject _getFidelity (@NonNull final FidelityResult aFidelity)
  {
    final IJsonArray aDocs = new JsonArray ();
    for (final DocumentFidelity aDoc : aFidelity.documents ())
      aDocs.add (new JsonObject ().add (CSchotspotResult.DOCUMENT, aDoc.document ())
                                  .add (CSchotspotResult.EQUAL, aDoc.equal ())
                                  .add (CSchotspotResult.MISSING_IN_PROFILE, new JsonArray ().addAll (aDoc.missingInProfile ()))
                                  .add (CSchotspotResult.EXTRA_IN_PROFILE, new JsonArray ().addAll (aDoc.extraInProfile ()))
                                  .addIfNotNull (CSchotspotResult.NOTE, aDoc.note ()));
    return new JsonObject ().add (CSchotspotResult.STYLE, _getStyle (aFidelity.style ()))
                            .addIfNotNull (CSchotspotResult.REFERENCE_TARGET, aFidelity.referenceTargetID ())
                            .add (CSchotspotResult.FAITHFUL, aFidelity.isFaithful ())
                            .addIfNotNull (CSchotspotResult.ERROR, aFidelity.errorMessage ())
                            .add (CSchotspotResult.DOCUMENTS, aDocs);
  }

  @NonNull
  private static FidelityResult _readFidelity (@NonNull final IJsonObject aObj)
  {
    final ICommonsList <DocumentFidelity> aDocs = new CommonsArrayList <> ();
    for (final IJsonObject aDoc : _getObjects (aObj, CSchotspotResult.DOCUMENTS))
      aDocs.add (new DocumentFidelity (_getString (aDoc, CSchotspotResult.DOCUMENT),
                                       aDoc.getAsBoolean (CSchotspotResult.EQUAL, false),
                                       readStringArray (aDoc.getAsArray (CSchotspotResult.MISSING_IN_PROFILE)),
                                       readStringArray (aDoc.getAsArray (CSchotspotResult.EXTRA_IN_PROFILE)),
                                       aDoc.getAsString (CSchotspotResult.NOTE)));
    return new FidelityResult (_readStyle (_getObject (aObj, CSchotspotResult.STYLE)),
                               aObj.getAsString (CSchotspotResult.REFERENCE_TARGET),
                               aDocs,
                               aObj.getAsString (CSchotspotResult.ERROR));
  }

  @NonNull
  private static IJsonObject _getEnvironment (@NonNull final EnvironmentInfo aEnv)
  {
    final IJsonObject aVersions = new JsonObject ();
    aEnv.libraryVersions ().forEach (aVersions::add);
    return new JsonObject ().add (CSchotspotResult.JAVA_VERSION, aEnv.javaVersion ())
                            .add (CSchotspotResult.JAVA_VENDOR, aEnv.javaVendor ())
                            .add (CSchotspotResult.VM_NAME, aEnv.vmName ())
                            .add (CSchotspotResult.OS_NAME, aEnv.osName ())
                            .add (CSchotspotResult.OS_VERSION, aEnv.osVersion ())
                            .add (CSchotspotResult.OS_ARCH, aEnv.osArch ())
                            .add (CSchotspotResult.AVAILABLE_PROCESSORS, aEnv.availableProcessors ())
                            .add (CSchotspotResult.FORK_JVM_ARGS, new JsonArray ().addAll (aEnv.forkJvmArgs ()))
                            .add (CSchotspotResult.LIBRARY_VERSIONS, aVersions);
  }

  @NonNull
  private static EnvironmentInfo _readEnvironment (@NonNull final IJsonObject aObj)
  {
    final ICommonsOrderedMap <String, String> aVersions = new CommonsLinkedHashMap <> ();
    final IJsonObject aVersionsObj = aObj.getAsObject (CSchotspotResult.LIBRARY_VERSIONS);
    if (aVersionsObj != null)
      for (final String sKey : aVersionsObj.keySet ())
        aVersions.put (sKey, aVersionsObj.getAsString (sKey));
    return new EnvironmentInfo (aObj.getAsString (CSchotspotResult.JAVA_VERSION, EnvironmentInfo.UNKNOWN),
                                aObj.getAsString (CSchotspotResult.JAVA_VENDOR, EnvironmentInfo.UNKNOWN),
                                aObj.getAsString (CSchotspotResult.VM_NAME, EnvironmentInfo.UNKNOWN),
                                aObj.getAsString (CSchotspotResult.OS_NAME, EnvironmentInfo.UNKNOWN),
                                aObj.getAsString (CSchotspotResult.OS_VERSION, EnvironmentInfo.UNKNOWN),
                                aObj.getAsString (CSchotspotResult.OS_ARCH, EnvironmentInfo.UNKNOWN),
                                aObj.getAsInt (CSchotspotResult.AVAILABLE_PROCESSORS, 0),
                                readStringArray (aObj.getAsArray (CSchotspotResult.FORK_JVM_ARGS)),
                                aVersions);
  }

  @NonNull
  private static IJsonObject _getSettings (@NonNull final RunSettingsInfo aSettings)
  {
    return new JsonObject ().add (CSchotspotResult.STYLE_IDS, new JsonArray ().addAll (aSettings.styleIDs ()))
                            .add (CSchotspotResult.PROCESSOR_IDS, new JsonArray ().addAll (aSettings.processorIDs ()))
                            .add (CSchotspotResult.QUICK, aSettings.quick ())
                            .add (CSchotspotResult.BENCHMARK_ENABLED, aSettings.benchmarkEnabled ())
                            .add (CSchotspotResult.PROFILE_ENABLED, aSettings.profileEnabled ())
                            .add (CSchotspotResult.FORKS, aSettings.forks ())
                            .add (CSchotspotResult.WARMUP_ITERATIONS, aSettings.warmupIterations ())
                            .add (CSchotspotResult.MAX_WARMUP_ITERATIONS, aSettings.maxWarmupIterations ())
                            .add (CSchotspotResult.MEASUREMENT_ITERATIONS, aSettings.measurementIterations ())
                            .add (CSchotspotResult.ITERATION_MILLIS, aSettings.iterationMillis ())
                            .add (CSchotspotResult.STEADY_STATE_THRESHOLD, aSettings.steadyStateThreshold ())
                            .add (CSchotspotResult.GC_BETWEEN_ITERATIONS, aSettings.gcBetweenIterations ())
                            .add (CSchotspotResult.FORK_JVM, aSettings.forkJvm ())
                            .add (CSchotspotResult.PROFILE_WARMUP_MILLIS, aSettings.profileWarmupMillis ())
                            .add (CSchotspotResult.PROFILE_ROUNDS, aSettings.profileRounds ());
  }

  @NonNull
  private static RunSettingsInfo _readSettings (@NonNull final IJsonObject aObj)
  {
    return new RunSettingsInfo (readStringArray (aObj.getAsArray (CSchotspotResult.STYLE_IDS)),
                                readStringArray (aObj.getAsArray (CSchotspotResult.PROCESSOR_IDS)),
                                aObj.getAsBoolean (CSchotspotResult.QUICK, false),
                                aObj.getAsBoolean (CSchotspotResult.BENCHMARK_ENABLED, false),
                                aObj.getAsBoolean (CSchotspotResult.PROFILE_ENABLED, false),
                                aObj.getAsInt (CSchotspotResult.FORKS, 0),
                                aObj.getAsInt (CSchotspotResult.WARMUP_ITERATIONS, 0),
                                aObj.getAsInt (CSchotspotResult.MAX_WARMUP_ITERATIONS, 0),
                                aObj.getAsInt (CSchotspotResult.MEASUREMENT_ITERATIONS, 0),
                                aObj.getAsLong (CSchotspotResult.ITERATION_MILLIS, 0),
                                aObj.getAsDouble (CSchotspotResult.STEADY_STATE_THRESHOLD, 0),
                                aObj.getAsBoolean (CSchotspotResult.GC_BETWEEN_ITERATIONS, false),
                                aObj.getAsBoolean (CSchotspotResult.FORK_JVM, false),
                                aObj.getAsLong (CSchotspotResult.PROFILE_WARMUP_MILLIS, 0),
                                aObj.getAsInt (CSchotspotResult.PROFILE_ROUNDS, 0));
  }

  /**
   * @param aResult
   *        The result. May not be <code>null</code>.
   * @return The JSON form, with the warnings of a default {@link ResultAnalyzer}. Never
   *         <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final HotspotRunResult aResult)
  {
    ValueEnforcer.notNull (aResult, "Result");

    final IJsonArray aDocuments = new JsonArray ();
    for (final DocumentInfo aDoc : aResult.documents ())
      aDocuments.add (new JsonObject ().add (CSchotspotResult.PATH, aDoc.path ())
                                       .add (CSchotspotResult.NAME, aDoc.name ())
                                       .add (CSchotspotResult.SIZE_BYTES, aDoc.sizeBytes ())
                                       .add (CSchotspotResult.SHA256, aDoc.sha256 ()));
    final IJsonArray aProfiles = new JsonArray ();
    for (final ProfileResult aProfile : aResult.profiles ())
      aProfiles.add (_getProfile (aProfile));
    final IJsonArray aFidelity = new JsonArray ();
    for (final FidelityResult aCheck : aResult.fidelity ())
      aFidelity.add (_getFidelity (aCheck));

    final IJsonObject ret = new JsonObject ();
    ret.add (CSchotspotResult.FORMAT_VERSION_NAME, aResult.formatVersion ())
       .add (CSchotspotResult.TOOL_VERSION, aResult.toolVersion ())
       .add (CSchotspotResult.STARTED_AT, aResult.startedAt ())
       .add (CSchotspotResult.SCHEMATRON,
             new JsonObject ().add (CSchotspotResult.PATH, aResult.schematronPath ())
                              .add (CSchotspotResult.SHA256, aResult.schematronSha256 ())
                              .add (CSchotspotResult.QUERY_BINDING, aResult.queryBinding ()))
       .add (CSchotspotResult.DOCUMENTS, aDocuments)
       .add (CSchotspotResult.ENVIRONMENT, _getEnvironment (aResult.environment ()))
       .add (CSchotspotResult.SETTINGS, _getSettings (aResult.settings ()));
    if (aResult.benchmark () != null)
      ret.add (CSchotspotResult.BENCHMARK, _getBenchmark (aResult.benchmark (), aResult.documents ()));
    ret.add (CSchotspotResult.PROFILES, aProfiles)
       .add (CSchotspotResult.FIDELITY, aFidelity)
       .add (CSchotspotResult.PROFILER_LIMITATIONS, new JsonArray ().addAll (aResult.profilerLimitations ()))
       .add (CSchotspotResult.NOTES, new JsonArray ().addAll (aResult.notes ()))
       .add (CSchotspotResult.WARNINGS, new JsonArray ().addAll (new ResultAnalyzer ().getAllWarnings (aResult)));
    return ret;
  }

  /**
   * @param aResult
   *        The result. May not be <code>null</code>.
   * @return The formatted JSON text. Never <code>null</code>.
   */
  @NonNull
  public static String getAsString (@NonNull final HotspotRunResult aResult)
  {
    return getAsJson (aResult).getAsJsonString (JsonWriterSettings.DEFAULT_SETTINGS_FORMATTED);
  }

  /**
   * @param aResult
   *        The result. May not be <code>null</code>.
   * @param aFile
   *        The target file. May not be <code>null</code>.
   * @return Success or failure. Never <code>null</code>.
   */
  @NonNull
  public static ESuccess writeToFile (@NonNull final HotspotRunResult aResult, @NonNull final File aFile)
  {
    ValueEnforcer.notNull (aFile, "File");

    return SimpleFileIO.writeFile (aFile, getAsString (aResult), StandardCharsets.UTF_8);
  }

  /**
   * Read a result back.
   *
   * @param aObj
   *        The JSON form. May not be <code>null</code>.
   * @return The result. Never <code>null</code>.
   * @throws IllegalArgumentException
   *         If the JSON is no valid result or has an unknown format version
   */
  @NonNull
  public static HotspotRunResult read (@NonNull final IJsonObject aObj)
  {
    ValueEnforcer.notNull (aObj, "Object");

    final int nFormatVersion = aObj.getAsInt (CSchotspotResult.FORMAT_VERSION_NAME, -1);
    if (nFormatVersion != CSchotspotResult.FORMAT_VERSION)
      throw new IllegalArgumentException ("Unsupported result format version " +
                                          nFormatVersion +
                                          "; this version reads " +
                                          CSchotspotResult.FORMAT_VERSION);
    final IJsonObject aSchematron = _getObject (aObj, CSchotspotResult.SCHEMATRON);
    final ICommonsList <DocumentInfo> aDocuments = new CommonsArrayList <> ();
    for (final IJsonObject aDoc : _getObjects (aObj, CSchotspotResult.DOCUMENTS))
      aDocuments.add (new DocumentInfo (_getString (aDoc, CSchotspotResult.PATH),
                                        _getString (aDoc, CSchotspotResult.NAME),
                                        aDoc.getAsLong (CSchotspotResult.SIZE_BYTES, 0),
                                        _getString (aDoc, CSchotspotResult.SHA256)));
    final IJsonObject aBenchmark = aObj.getAsObject (CSchotspotResult.BENCHMARK);
    final ICommonsList <ProfileResult> aProfiles = new CommonsArrayList <> ();
    for (final IJsonObject aProfile : _getObjects (aObj, CSchotspotResult.PROFILES))
      aProfiles.add (_readProfile (aProfile));
    final ICommonsList <FidelityResult> aFidelity = new CommonsArrayList <> ();
    for (final IJsonObject aCheck : _getObjects (aObj, CSchotspotResult.FIDELITY))
      aFidelity.add (_readFidelity (aCheck));
    return new HotspotRunResult (nFormatVersion,
                                 _getString (aObj, CSchotspotResult.TOOL_VERSION),
                                 _getString (aObj, CSchotspotResult.STARTED_AT),
                                 _getString (aSchematron, CSchotspotResult.PATH),
                                 _getString (aSchematron, CSchotspotResult.SHA256),
                                 _getString (aSchematron, CSchotspotResult.QUERY_BINDING),
                                 aDocuments,
                                 _readEnvironment (_getObject (aObj, CSchotspotResult.ENVIRONMENT)),
                                 _readSettings (_getObject (aObj, CSchotspotResult.SETTINGS)),
                                 aBenchmark == null ? null : _readBenchmark (aBenchmark),
                                 aProfiles,
                                 aFidelity,
                                 readStringArray (aObj.getAsArray (CSchotspotResult.PROFILER_LIMITATIONS)),
                                 readStringArray (aObj.getAsArray (CSchotspotResult.NOTES)));
  }

  /**
   * Read a result file.
   *
   * @param aFile
   *        The file. May not be <code>null</code>.
   * @return The result. Never <code>null</code>.
   * @throws IllegalArgumentException
   *         If the file cannot be read or is no valid result
   */
  @NonNull
  public static HotspotRunResult readFromFile (@NonNull final File aFile)
  {
    ValueEnforcer.notNull (aFile, "File");

    final IJsonObject aObj = readObjectFromFile (aFile);
    if (aObj == null)
      throw new IllegalArgumentException ("The file '" + aFile + "' contains no JSON object");
    return read (aObj);
  }
}
