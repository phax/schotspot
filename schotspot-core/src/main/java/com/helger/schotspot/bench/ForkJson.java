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

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.json.IJsonArray;
import com.helger.json.IJsonObject;
import com.helger.json.JsonArray;
import com.helger.json.JsonObject;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.result.json.HotspotResultJson;

/**
 * JSON form of the request a forked JVM receives. The fork returns its result in the JSON form of
 * the result library ({@link HotspotResultJson#getAsJson(com.helger.schotspot.result.model.ForkResult)}),
 * which is also embedded in the result file of a run.
 *
 * @author Philip Helger
 */
@Immutable
public final class ForkJson
{
  private ForkJson ()
  {}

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
    for (final String sPath : HotspotResultJson.readStringArray (aObj.getAsArray ("documents")))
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
}
