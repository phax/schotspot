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

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.state.ESuccess;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.io.file.SimpleFileIO;
import com.helger.json.IJsonArray;
import com.helger.json.IJsonObject;
import com.helger.json.JsonArray;
import com.helger.json.JsonObject;
import com.helger.json.serialize.JsonWriterSettings;
import com.helger.schotspot.bench.BenchmarkResult;
import com.helger.schotspot.bench.ForkJson;
import com.helger.schotspot.bench.ForkResult;
import com.helger.schotspot.bench.SampleStatistics;
import com.helger.schotspot.bench.TargetBenchmarkResult;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EExpressionKind;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.model.ExpressionRef;
import com.helger.schotspot.profile.DocumentProfile;
import com.helger.schotspot.profile.ExpressionProfile;
import com.helger.schotspot.profile.ProfileResult;
import com.helger.schotspot.run.DocumentInfo;
import com.helger.schotspot.run.EnvironmentInfo;
import com.helger.schotspot.run.FidelityResult;
import com.helger.schotspot.run.FidelityResult.DocumentFidelity;
import com.helger.schotspot.run.HotspotRunResult;
import com.helger.schotspot.run.RunSettingsInfo;

/**
 * The structured (JSON) form of a {@link HotspotRunResult}. It contains the raw measurements
 * (every iteration of every fork) and, for readers that do not want to compute them, the derived
 * statistics (<code>summary</code> objects). Reading a result back uses only the raw data, so all
 * statistics are recomputed the same way.
 * <p>
 * All times are nanoseconds, all sizes bytes. The format carries a <code>formatVersion</code>;
 * readers reject versions they do not know.
 *
 * @author Philip Helger
 */
@Immutable
public final class HotspotResultJson
{
  private HotspotResultJson ()
  {}

  @NonNull
  private static IJsonObject _getStatistics (@NonNull final SampleStatistics aStats)
  {
    return new JsonObject ().add ("count", aStats.count ())
                            .add ("median", aStats.median ())
                            .add ("ciLow", aStats.ciLow ())
                            .add ("ciHigh", aStats.ciHigh ())
                            .add ("ciConfidence", aStats.ciConfidence ())
                            .add ("mean", aStats.mean ())
                            .add ("stdDev", aStats.stdDev ())
                            .add ("mad", aStats.mad ())
                            .add ("min", aStats.min ())
                            .add ("max", aStats.max ());
  }

  @NonNull
  private static IJsonObject _getTargetSummary (@NonNull final TargetBenchmarkResult aTarget,
                                                @NonNull final ICommonsList <DocumentInfo> aDocuments)
  {
    final IJsonObject ret = new JsonObject ();
    if (!aTarget.hasMeasurements ())
      return ret.add ("measured", false);
    final IJsonArray aDocs = new JsonArray ();
    for (int i = 0; i < aDocuments.size (); ++i)
      aDocs.add (new JsonObject ().add ("name", aDocuments.get (i).name ())
                                  .add ("nanos", _getStatistics (aTarget.getDocumentStatistics (i))));
    return ret.add ("measured", true)
              .add ("passNanos", _getStatistics (aTarget.getPassStatistics ()))
              .add ("setupNanos", _getStatistics (aTarget.getSetupStatistics ()))
              .add ("firstPassNanos", _getStatistics (aTarget.getFirstPassStatistics ()))
              .add ("allocatedBytesPerPass", _getStatistics (aTarget.getAllocationStatistics ()))
              .add ("forkSpread", aTarget.getForkSpread ())
              .add ("gcTimeShare", aTarget.getGcTimeShare ())
              .add ("warmupSteady", aTarget.isWarmupSteadyInAllForks ())
              .add ("outputStable", aTarget.isOutputStable ())
              .add ("documents", aDocs);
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
        aForks.add (ForkJson.getAsJson (aFork));
      aTargets.add (new JsonObject ().add ("target", aTarget.target ().getID ())
                                     .add ("style", aTarget.target ().style ().getID ())
                                     .add ("processor", aTarget.target ().processor ().getID ())
                                     .add ("summary", _getTargetSummary (aTarget, aDocuments))
                                     .add ("forks", aForks));
    }
    return new JsonObject ().add ("ranking",
                                  new JsonArray ().addAll (aBenchmark.getRanking ().getAllMapped (x -> x.target ().getID ())))
                            .add ("targets", aTargets);
  }

  @NonNull
  private static IJsonObject _getProfile (@NonNull final ProfileResult aProfile)
  {
    final IJsonArray aExpressions = new JsonArray ();
    for (final ExpressionProfile aExpr : aProfile.expressions ())
    {
      final ExpressionRef aRef = aExpr.ref ();
      aExpressions.add (new JsonObject ().add ("key", aRef.getKey ())
                                         .add ("kind", aRef.kind ().getID ())
                                         .add ("pattern", aRef.patternID ())
                                         .add ("rule", aRef.ruleID ())
                                         .add ("indexInRule", aRef.indexInRule ())
                                         .addIfNotNull ("assertID", aRef.assertID ())
                                         .add ("expression", aRef.expression ())
                                         .add ("evaluations", aExpr.evaluations ())
                                         .add ("steps", aExpr.steps ())
                                         .add ("nanos", aExpr.nanos ())
                                         .add ("allocatedBytes", aExpr.allocatedBytes ())
                                         .add ("trueCount", aExpr.trueCount ())
                                         .add ("deterministic", aExpr.deterministic ())
                                         .addIfNotNull ("error", aExpr.errorMessage ()));
    }
    final IJsonArray aDocs = new JsonArray ();
    for (final DocumentProfile aDoc : aProfile.documents ())
      aDocs.add (new JsonObject ().add ("document", aDoc.documentName ())
                                  .add ("nanos", aDoc.nanos ())
                                  .add ("steps", aDoc.steps ())
                                  .add ("firedResults", new JsonArray ().addAll (aDoc.firedResults ()))
                                  .addIfNotNull ("error", aDoc.errorMessage ()));
    return new JsonObject ().add ("style", aProfile.style ().getID ())
                            .add ("processor", EXsltProcessor.PHOXTROT.getID ())
                            .add ("measuredRounds", aProfile.measuredRounds ())
                            .add ("attributesVisited", aProfile.attributesVisited ())
                            .add ("allocationMeasured", aProfile.allocationMeasured ())
                            .add ("totalSteps", aProfile.getTotalSteps ())
                            .add ("totalNanos", aProfile.getTotalNanos ())
                            .add ("totalEvaluations", aProfile.getTotalEvaluations ())
                            .add ("expressions", aExpressions)
                            .add ("documents", aDocs);
  }

  @NonNull
  private static IJsonObject _getFidelity (@NonNull final FidelityResult aFidelity)
  {
    final IJsonArray aDocs = new JsonArray ();
    for (final DocumentFidelity aDoc : aFidelity.documents ())
      aDocs.add (new JsonObject ().add ("document", aDoc.document ())
                                  .add ("equal", aDoc.equal ())
                                  .add ("missingInProfile", new JsonArray ().addAll (aDoc.missingInProfile ()))
                                  .add ("extraInProfile", new JsonArray ().addAll (aDoc.extraInProfile ()))
                                  .addIfNotNull ("note", aDoc.note ()));
    return new JsonObject ().add ("style", aFidelity.style ().getID ())
                            .addIfNotNull ("referenceTarget", aFidelity.referenceTargetID ())
                            .add ("faithful", aFidelity.isFaithful ())
                            .addIfNotNull ("error", aFidelity.errorMessage ())
                            .add ("documents", aDocs);
  }

  @NonNull
  private static IJsonObject _getEnvironment (@NonNull final EnvironmentInfo aEnv)
  {
    final IJsonObject aVersions = new JsonObject ();
    aEnv.libraryVersions ().forEach (aVersions::add);
    return new JsonObject ().add ("javaVersion", aEnv.javaVersion ())
                            .add ("javaVendor", aEnv.javaVendor ())
                            .add ("vmName", aEnv.vmName ())
                            .add ("osName", aEnv.osName ())
                            .add ("osVersion", aEnv.osVersion ())
                            .add ("osArch", aEnv.osArch ())
                            .add ("availableProcessors", aEnv.availableProcessors ())
                            .add ("forkJvmArgs", new JsonArray ().addAll (aEnv.forkJvmArgs ()))
                            .add ("libraryVersions", aVersions);
  }

  @NonNull
  private static IJsonObject _getSettings (@NonNull final RunSettingsInfo aSettings)
  {
    return new JsonObject ().add ("styles", new JsonArray ().addAll (aSettings.styles ().getAllMapped (EDispatchStyle::getID)))
                            .add ("processors",
                                  new JsonArray ().addAll (aSettings.processors ().getAllMapped (EXsltProcessor::getID)))
                            .add ("quick", aSettings.quick ())
                            .add ("benchmarkEnabled", aSettings.benchmarkEnabled ())
                            .add ("profileEnabled", aSettings.profileEnabled ())
                            .add ("forks", aSettings.forks ())
                            .add ("warmupIterations", aSettings.warmupIterations ())
                            .add ("maxWarmupIterations", aSettings.maxWarmupIterations ())
                            .add ("measurementIterations", aSettings.measurementIterations ())
                            .add ("iterationMillis", aSettings.iterationMillis ())
                            .add ("steadyStateThreshold", aSettings.steadyStateThreshold ())
                            .add ("gcBetweenIterations", aSettings.gcBetweenIterations ())
                            .add ("forkJvm", aSettings.forkJvm ())
                            .add ("profileWarmupMillis", aSettings.profileWarmupMillis ())
                            .add ("profileRounds", aSettings.profileRounds ());
  }

  /**
   * @param aResult
   *        The result. May not be <code>null</code>.
   * @return The JSON form. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final HotspotRunResult aResult)
  {
    ValueEnforcer.notNull (aResult, "Result");
    final IJsonArray aDocuments = new JsonArray ();
    for (final DocumentInfo aDoc : aResult.documents ())
      aDocuments.add (new JsonObject ().add ("path", aDoc.path ())
                                       .add ("name", aDoc.name ())
                                       .add ("sizeBytes", aDoc.sizeBytes ())
                                       .add ("sha256", aDoc.sha256 ()));
    final IJsonArray aProfiles = new JsonArray ();
    for (final ProfileResult aProfile : aResult.profiles ())
      aProfiles.add (_getProfile (aProfile));
    final IJsonArray aFidelity = new JsonArray ();
    for (final FidelityResult aCheck : aResult.fidelity ())
      aFidelity.add (_getFidelity (aCheck));

    final IJsonObject ret = new JsonObject ();
    ret.add ("formatVersion", aResult.formatVersion ())
       .add ("toolVersion", aResult.toolVersion ())
       .add ("startedAt", aResult.startedAt ())
       .add ("schematron",
             new JsonObject ().add ("path", aResult.schematronPath ())
                              .add ("sha256", aResult.schematronSha256 ())
                              .add ("queryBinding", aResult.queryBinding ()))
       .add ("documents", aDocuments)
       .add ("environment", _getEnvironment (aResult.environment ()))
       .add ("settings", _getSettings (aResult.settings ()));
    if (aResult.benchmark () != null)
      ret.add ("benchmark", _getBenchmark (aResult.benchmark (), aResult.documents ()));
    ret.add ("profiles", aProfiles)
       .add ("fidelity", aFidelity)
       .add ("profilerLimitations", new JsonArray ().addAll (aResult.profilerLimitations ()))
       .add ("warnings", new JsonArray ().addAll (aResult.warnings ()));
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

  @NonNull
  private static <T> T _notNull (@Nullable final T aValue, @NonNull final String sWhat)
  {
    if (aValue == null)
      throw new IllegalArgumentException ("Invalid result file: unknown or missing " + sWhat);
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

  @NonNull
  private static EDispatchStyle _readStyle (@NonNull final String sID)
  {
    return _notNull (EDispatchStyle.getFromIDOrNull (sID), "style '" + sID + "'");
  }

  @NonNull
  private static ProfileResult _readProfile (@NonNull final IJsonObject aObj)
  {
    final EDispatchStyle eStyle = _readStyle (_getString (aObj, "style"));
    final ICommonsList <ExpressionProfile> aExpressions = new CommonsArrayList <> ();
    for (final IJsonObject aExpr : _getObjects (aObj, "expressions"))
    {
      final String sKind = _getString (aExpr, "kind");
      final ExpressionRef aRef = new ExpressionRef (_notNull (EExpressionKind.getFromIDOrNull (sKind), "kind '" + sKind + "'"),
                                                    _getString (aExpr, "expression"),
                                                    _getString (aExpr, "pattern"),
                                                    _getString (aExpr, "rule"),
                                                    aExpr.getAsInt ("indexInRule", 0),
                                                    aExpr.getAsString ("assertID"));
      aExpressions.add (new ExpressionProfile (aRef,
                                               aExpr.getAsLong ("evaluations", 0),
                                               aExpr.getAsLong ("steps", 0),
                                               aExpr.getAsLong ("nanos", 0),
                                               aExpr.getAsLong ("allocatedBytes", -1),
                                               aExpr.getAsLong ("trueCount", 0),
                                               aExpr.getAsBoolean ("deterministic", true),
                                               aExpr.getAsString ("error")));
    }
    final ICommonsList <DocumentProfile> aDocs = new CommonsArrayList <> ();
    for (final IJsonObject aDoc : _getObjects (aObj, "documents"))
      aDocs.add (new DocumentProfile (_getString (aDoc, "document"),
                                      aDoc.getAsLong ("nanos", 0),
                                      aDoc.getAsLong ("steps", 0),
                                      ForkJson.readStringArray (aDoc.getAsArray ("firedResults")),
                                      aDoc.getAsString ("error")));
    return new ProfileResult (eStyle,
                              aObj.getAsInt ("measuredRounds", 1),
                              aObj.getAsBoolean ("attributesVisited", false),
                              aObj.getAsBoolean ("allocationMeasured", false),
                              aExpressions,
                              aDocs);
  }

  @NonNull
  private static FidelityResult _readFidelity (@NonNull final IJsonObject aObj)
  {
    final ICommonsList <DocumentFidelity> aDocs = new CommonsArrayList <> ();
    for (final IJsonObject aDoc : _getObjects (aObj, "documents"))
      aDocs.add (new DocumentFidelity (_getString (aDoc, "document"),
                                       aDoc.getAsBoolean ("equal", false),
                                       ForkJson.readStringArray (aDoc.getAsArray ("missingInProfile")),
                                       ForkJson.readStringArray (aDoc.getAsArray ("extraInProfile")),
                                       aDoc.getAsString ("note")));
    return new FidelityResult (_readStyle (_getString (aObj, "style")),
                               aObj.getAsString ("referenceTarget"),
                               aDocs,
                               aObj.getAsString ("error"));
  }

  @NonNull
  private static EnvironmentInfo _readEnvironment (@NonNull final IJsonObject aObj)
  {
    final ICommonsOrderedMap <String, String> aVersions = new CommonsLinkedHashMap <> ();
    final IJsonObject aVersionsObj = aObj.getAsObject ("libraryVersions");
    if (aVersionsObj != null)
      for (final String sKey : aVersionsObj.keySet ())
        aVersions.put (sKey, aVersionsObj.getAsString (sKey));
    return new EnvironmentInfo (aObj.getAsString ("javaVersion", EnvironmentInfo.UNKNOWN),
                                aObj.getAsString ("javaVendor", EnvironmentInfo.UNKNOWN),
                                aObj.getAsString ("vmName", EnvironmentInfo.UNKNOWN),
                                aObj.getAsString ("osName", EnvironmentInfo.UNKNOWN),
                                aObj.getAsString ("osVersion", EnvironmentInfo.UNKNOWN),
                                aObj.getAsString ("osArch", EnvironmentInfo.UNKNOWN),
                                aObj.getAsInt ("availableProcessors", 0),
                                ForkJson.readStringArray (aObj.getAsArray ("forkJvmArgs")),
                                aVersions);
  }

  @NonNull
  private static RunSettingsInfo _readSettings (@NonNull final IJsonObject aObj)
  {
    final ICommonsList <EDispatchStyle> aStyles = new CommonsArrayList <> ();
    for (final String sID : ForkJson.readStringArray (aObj.getAsArray ("styles")))
      aStyles.add (_readStyle (sID));
    final ICommonsList <EXsltProcessor> aProcessors = new CommonsArrayList <> ();
    for (final String sID : ForkJson.readStringArray (aObj.getAsArray ("processors")))
      aProcessors.add (_notNull (EXsltProcessor.getFromIDOrNull (sID), "processor '" + sID + "'"));
    return new RunSettingsInfo (aStyles,
                                aProcessors,
                                aObj.getAsBoolean ("quick", false),
                                aObj.getAsBoolean ("benchmarkEnabled", false),
                                aObj.getAsBoolean ("profileEnabled", false),
                                aObj.getAsInt ("forks", 0),
                                aObj.getAsInt ("warmupIterations", 0),
                                aObj.getAsInt ("maxWarmupIterations", 0),
                                aObj.getAsInt ("measurementIterations", 0),
                                aObj.getAsLong ("iterationMillis", 0),
                                aObj.getAsDouble ("steadyStateThreshold", 0),
                                aObj.getAsBoolean ("gcBetweenIterations", false),
                                aObj.getAsBoolean ("forkJvm", false),
                                aObj.getAsLong ("profileWarmupMillis", 0),
                                aObj.getAsInt ("profileRounds", 0));
  }

  @NonNull
  private static BenchmarkResult _readBenchmark (@NonNull final IJsonObject aObj)
  {
    final ICommonsList <TargetBenchmarkResult> aTargets = new CommonsArrayList <> ();
    for (final IJsonObject aTarget : _getObjects (aObj, "targets"))
    {
      final String sTarget = _getString (aTarget, "target");
      final ICommonsList <ForkResult> aForks = new CommonsArrayList <> ();
      for (final IJsonObject aFork : _getObjects (aTarget, "forks"))
        aForks.add (ForkJson.readResult (aFork));
      aTargets.add (new TargetBenchmarkResult (_notNull (BenchmarkTarget.parseOrNull (sTarget), "target '" + sTarget + "'"),
                                               aForks));
    }
    return new BenchmarkResult (aTargets);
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
    final int nFormatVersion = aObj.getAsInt ("formatVersion", -1);
    if (nFormatVersion != HotspotRunResult.CURRENT_FORMAT_VERSION)
      throw new IllegalArgumentException ("Unsupported result format version " +
                                          nFormatVersion +
                                          "; this version reads " +
                                          HotspotRunResult.CURRENT_FORMAT_VERSION);
    final IJsonObject aSchematron = _getObject (aObj, "schematron");
    final ICommonsList <DocumentInfo> aDocuments = new CommonsArrayList <> ();
    for (final IJsonObject aDoc : _getObjects (aObj, "documents"))
      aDocuments.add (new DocumentInfo (_getString (aDoc, "path"),
                                        _getString (aDoc, "name"),
                                        aDoc.getAsLong ("sizeBytes", 0),
                                        _getString (aDoc, "sha256")));
    final IJsonObject aBenchmark = aObj.getAsObject ("benchmark");
    final ICommonsList <ProfileResult> aProfiles = new CommonsArrayList <> ();
    for (final IJsonObject aProfile : _getObjects (aObj, "profiles"))
      aProfiles.add (_readProfile (aProfile));
    final ICommonsList <FidelityResult> aFidelity = new CommonsArrayList <> ();
    for (final IJsonObject aCheck : _getObjects (aObj, "fidelity"))
      aFidelity.add (_readFidelity (aCheck));
    return new HotspotRunResult (nFormatVersion,
                                 _getString (aObj, "toolVersion"),
                                 _getString (aObj, "startedAt"),
                                 _getString (aSchematron, "path"),
                                 _getString (aSchematron, "sha256"),
                                 _getString (aSchematron, "queryBinding"),
                                 aDocuments,
                                 _readEnvironment (_getObject (aObj, "environment")),
                                 _readSettings (_getObject (aObj, "settings")),
                                 aBenchmark == null ? null : _readBenchmark (aBenchmark),
                                 aProfiles,
                                 aFidelity,
                                 ForkJson.readStringArray (aObj.getAsArray ("profilerLimitations")),
                                 ForkJson.readStringArray (aObj.getAsArray ("warnings")));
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
    final IJsonObject aObj = ForkJson.readObjectFromFile (aFile);
    if (aObj == null)
      throw new IllegalArgumentException ("The file '" + aFile + "' contains no JSON object");
    return read (aObj);
  }
}
