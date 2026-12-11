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
package com.helger.schotspot.bench;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.json.IJson;
import com.helger.json.IJsonArray;
import com.helger.json.IJsonObject;
import com.helger.json.JsonArray;
import com.helger.json.JsonObject;
import com.helger.json.serialize.JsonReader;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.svrl.SvrlSummary;

/**
 * JSON form of the fork data: the request a forked JVM receives and the result it returns. The
 * same form is embedded in the result file of a run, so that the raw measurements stay available.
 *
 * @author Philip Helger
 */
@Immutable
public final class ForkJson
{
  private ForkJson ()
  {}

  @NonNull
  private static IJsonArray _getLongArray (final long @NonNull [] aValues)
  {
    final IJsonArray ret = new JsonArray ();
    for (final long n : aValues)
      ret.add (n);
    return ret;
  }

  private static long @NonNull [] _readLongArray (@Nullable final IJsonArray aArray)
  {
    if (aArray == null)
      return new long [0];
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

  @NonNull
  private static BenchmarkTarget _readTarget (@NonNull final IJsonObject aObj)
  {
    final String sTarget = aObj.getAsString ("target");
    final BenchmarkTarget ret = BenchmarkTarget.parseOrNull (sTarget);
    if (ret == null)
      throw new IllegalArgumentException ("Unknown target '" + sTarget + "'");
    return ret;
  }

  /**
   * @param aRequest
   *        The request. May not be <code>null</code>.
   * @return Its JSON form. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final ForkRequest aRequest)
  {
    ValueEnforcer.notNull (aRequest, "Request");
    final IJsonArray aXmls = new JsonArray ();
    for (final File aFile : aRequest.xmlFiles ())
      aXmls.add (aFile.getAbsolutePath ());
    return new JsonObject ().add ("schematron", aRequest.schematronFile ().getAbsolutePath ())
                            .add ("documents", aXmls)
                            .add ("target", aRequest.target ().getID ())
                            .add ("forkIndex", aRequest.forkIndex ())
                            .add ("warmupIterations", aRequest.warmupIterations ())
                            .add ("maxWarmupIterations", aRequest.maxWarmupIterations ())
                            .add ("measurementIterations", aRequest.measurementIterations ())
                            .add ("iterationMillis", aRequest.iterationMillis ())
                            .add ("steadyStateThreshold", aRequest.steadyStateThreshold ())
                            .add ("gcBetweenIterations", aRequest.gcBetweenIterations ());
  }

  /**
   * @param aObj
   *        The JSON form. May not be <code>null</code>.
   * @return The request. Never <code>null</code>.
   */
  @NonNull
  public static ForkRequest readRequest (@NonNull final IJsonObject aObj)
  {
    ValueEnforcer.notNull (aObj, "Object");
    final ICommonsList <File> aXmls = new CommonsArrayList <> ();
    for (final String sPath : readStringArray (aObj.getAsArray ("documents")))
      aXmls.add (new File (sPath));
    return new ForkRequest (new File (aObj.getAsString ("schematron")),
                            aXmls,
                            _readTarget (aObj),
                            aObj.getAsInt ("forkIndex", 0),
                            aObj.getAsInt ("warmupIterations", BenchmarkSettings.DEFAULT_WARMUP_ITERATIONS),
                            aObj.getAsInt ("maxWarmupIterations", BenchmarkSettings.DEFAULT_MAX_WARMUP_ITERATIONS),
                            aObj.getAsInt ("measurementIterations", BenchmarkSettings.DEFAULT_MEASUREMENT_ITERATIONS),
                            aObj.getAsLong ("iterationMillis", BenchmarkSettings.DEFAULT_ITERATION_MILLIS),
                            aObj.getAsDouble ("steadyStateThreshold", BenchmarkSettings.DEFAULT_STEADY_STATE_THRESHOLD),
                            aObj.getAsBoolean ("gcBetweenIterations", true));
  }

  /**
   * @param aIteration
   *        The iteration. May not be <code>null</code>.
   * @return Its JSON form. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final IterationResult aIteration)
  {
    ValueEnforcer.notNull (aIteration, "Iteration");
    return new JsonObject ().add ("passes", aIteration.passes ())
                            .add ("nanosPerPass", aIteration.nanosPerPass ())
                            .add ("allocatedBytesPerPass", aIteration.allocatedBytesPerPass ())
                            .add ("gcCount", aIteration.gcCount ())
                            .add ("gcMillis", aIteration.gcMillis ())
                            .add ("documentNanosPerPass", _getLongArray (aIteration.documentNanosPerPass ()));
  }

  @NonNull
  private static IterationResult _readIteration (@NonNull final IJsonObject aObj)
  {
    return new IterationResult (aObj.getAsInt ("passes", 1),
                                aObj.getAsLong ("nanosPerPass", 0),
                                aObj.getAsLong ("allocatedBytesPerPass", -1),
                                aObj.getAsLong ("gcCount", 0),
                                aObj.getAsLong ("gcMillis", 0),
                                _readLongArray (aObj.getAsArray ("documentNanosPerPass")));
  }

  @NonNull
  private static ICommonsList <IterationResult> _readIterations (@Nullable final IJsonArray aArray)
  {
    final ICommonsList <IterationResult> ret = new CommonsArrayList <> ();
    if (aArray != null)
      for (final IJsonObject aObj : aArray.iteratorObjects ())
        ret.add (_readIteration (aObj));
    return ret;
  }

  /**
   * @param aSummary
   *        The summary. May not be <code>null</code>.
   * @return Its JSON form. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final SvrlSummary aSummary)
  {
    ValueEnforcer.notNull (aSummary, "Summary");
    return new JsonObject ().addIfNotNull ("digest", aSummary.digest ())
                            .add ("resultIDs", new JsonArray ().addAll (aSummary.resultIDs ()))
                            .add ("firedRuleCount", aSummary.firedRuleCount ())
                            .addIfNotNull ("error", aSummary.errorMessage ());
  }

  /**
   * @param aObj
   *        The JSON form. May not be <code>null</code>.
   * @return The summary. Never <code>null</code>.
   */
  @NonNull
  public static SvrlSummary readSummary (@NonNull final IJsonObject aObj)
  {
    ValueEnforcer.notNull (aObj, "Object");
    return new SvrlSummary (aObj.getAsString ("digest"),
                            readStringArray (aObj.getAsArray ("resultIDs")),
                            aObj.getAsInt ("firedRuleCount", 0),
                            aObj.getAsString ("error"));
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
      aWarmup.add (getAsJson (aIteration));
    final IJsonArray aIterations = new JsonArray ();
    for (final IterationResult aIteration : aResult.iterations ())
      aIterations.add (getAsJson (aIteration));
    final IJsonArray aDocuments = new JsonArray ();
    for (final SvrlSummary aSummary : aResult.documents ())
      aDocuments.add (getAsJson (aSummary));
    return new JsonObject ().add ("target", aResult.target ().getID ())
                            .add ("forkIndex", aResult.forkIndex ())
                            .addIfNotNull ("error", aResult.errorMessage ())
                            .add ("setupNanos", aResult.setupNanos ())
                            .add ("firstPassNanos", aResult.firstPassNanos ())
                            .add ("warmupSteady", aResult.warmupSteady ())
                            .add ("outputStable", aResult.outputStable ())
                            .add ("warmupIterations", aWarmup)
                            .add ("iterations", aIterations)
                            .add ("documents", aDocuments);
  }

  /**
   * @param aObj
   *        The JSON form. May not be <code>null</code>.
   * @return The fork result. Never <code>null</code>.
   */
  @NonNull
  public static ForkResult readResult (@NonNull final IJsonObject aObj)
  {
    ValueEnforcer.notNull (aObj, "Object");
    final ICommonsList <SvrlSummary> aDocuments = new CommonsArrayList <> ();
    final IJsonArray aDocArray = aObj.getAsArray ("documents");
    if (aDocArray != null)
      for (final IJsonObject aDoc : aDocArray.iteratorObjects ())
        aDocuments.add (readSummary (aDoc));
    return new ForkResult (_readTarget (aObj),
                           aObj.getAsInt ("forkIndex", 0),
                           aObj.getAsString ("error"),
                           aObj.getAsLong ("setupNanos", 0),
                           aObj.getAsLong ("firstPassNanos", 0),
                           _readIterations (aObj.getAsArray ("warmupIterations")),
                           aObj.getAsBoolean ("warmupSteady", false),
                           _readIterations (aObj.getAsArray ("iterations")),
                           aDocuments,
                           aObj.getAsBoolean ("outputStable", false));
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
}
