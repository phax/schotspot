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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.CSchotspotTestFiles;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.model.ForkResult;
import com.helger.schotspot.result.model.IterationResult;

/**
 * Test class for {@link ForkWorkload}, {@link ForkJson} and {@link ProcessForkExecutor}.
 *
 * @author Philip Helger
 */
public final class ForkWorkloadTest
{
  @Test
  public void testIsSteady ()
  {
    final ICommonsList <IterationResult> aIterations = new CommonsArrayList <> ();
    aIterations.add (new IterationResult (1, 200, -1, 0, 0, new long [0]));
    assertFalse (ForkWorkload.isSteady (aIterations, 0.05));
    aIterations.add (new IterationResult (1, 100, -1, 0, 0, new long [0]));
    assertFalse (ForkWorkload.isSteady (aIterations, 0.05));
    aIterations.add (new IterationResult (1, 102, -1, 0, 0, new long [0]));
    // Window is 200, 100, 102
    assertFalse (ForkWorkload.isSteady (aIterations, 0.05));
    aIterations.add (new IterationResult (1, 101, -1, 0, 0, new long [0]));
    // Window is 100, 102, 101: 2 % spread
    assertTrue (ForkWorkload.isSteady (aIterations, 0.05));
    assertFalse (ForkWorkload.isSteady (aIterations, 0.01));
  }

  @Test
  public void testIsSteadyDetectsTrend ()
  {
    final ICommonsList <IterationResult> aIterations = new CommonsArrayList <> ();
    for (final long n : new long [] { 112, 111, 110, 102, 101, 100 })
      aIterations.add (new IterationResult (1, n, -1, 0, 0, new long [0]));
    // The last three are within 2 %, but 10 % faster than the three before
    assertFalse (ForkWorkload.isSteady (aIterations, 0.05));
    for (final long n : new long [] { 101, 100, 101 })
      aIterations.add (new IterationResult (1, n, -1, 0, 0, new long [0]));
    assertTrue (ForkWorkload.isSteady (aIterations, 0.05));
  }

  @Test
  public void testRequestJsonRoundTrip ()
  {
    final ForkRequest aRequest = ForkRequest.create (CSchotspotTestFiles.SIMPLE_SCH,
                                                     CSchotspotTestFiles.getSimpleDocuments (),
                                                     new BenchmarkTarget (EDispatchStyle.SCHXSLT2, EXsltProcessor.PHOXTROT),
                                                     2,
                                                     BenchmarkSettings.createQuick ());
    final ForkRequest aRead = ForkJson.readRequest (ForkJson.getAsJson (aRequest));
    assertEquals (aRequest.target (), aRead.target ());
    assertEquals (aRequest.forkIndex (), aRead.forkIndex ());
    assertEquals (aRequest.iterationMillis (), aRead.iterationMillis ());
    assertEquals (aRequest.steadyStateThreshold (), aRead.steadyStateThreshold (), 1e-9);
    assertEquals (aRequest.xmlFiles ().getAllMapped (File::getAbsolutePath), aRead.xmlFiles ().getAllMapped (File::getPath));
  }

  @Test
  public void testSetupError ()
  {
    final ForkRequest aRequest = ForkRequest.create (new File ("src/test/resources/does-not-exist.sch"),
                                                     CSchotspotTestFiles.getSimpleDocuments (),
                                                     new BenchmarkTarget (EDispatchStyle.ISO, EXsltProcessor.SAXON),
                                                     0,
                                                     BenchmarkSettings.createQuick ());
    final ForkResult aResult = ForkWorkload.run (aRequest);
    assertFalse (aResult.isSuccess ());
    assertNotNull (aResult.errorMessage ());
  }

  /**
   * One real fork in a new JVM - the way the benchmark runs by default.
   */
  @Test
  public void testProcessFork ()
  {
    final BenchmarkSettings aSettings = new BenchmarkSettings ().setForks (1)
                                                                .setWarmupIterations (1)
                                                                .setMaxWarmupIterations (1)
                                                                .setMeasurementIterations (2)
                                                                .setIterationMillis (20)
                                                                .setHeapMB (256);
    final ForkRequest aRequest = ForkRequest.create (CSchotspotTestFiles.SIMPLE_SCH,
                                                     CSchotspotTestFiles.getSimpleDocuments (),
                                                     new BenchmarkTarget (EDispatchStyle.ISO, EXsltProcessor.PHOXTROT),
                                                     0,
                                                     aSettings);
    final ForkResult aResult = new ProcessForkExecutor (aSettings).execute (aRequest);
    assertNull (aResult.errorMessage (), aResult.errorMessage ());
    assertTrue (aResult.isSuccess ());
    assertEquals (2, aResult.iterations ().size ());
    assertEquals (3, aResult.documents ().size ());
    assertTrue (aResult.outputStable ());
    // Round trip of the result
    assertEquals (HotspotResultJson.getAsJson (aResult).getAsJsonString (),
                  HotspotResultJson.getAsJson (HotspotResultJson.readForkResult (HotspotResultJson.getAsJson (aResult)))
                                   .getAsJsonString ());
  }
}
