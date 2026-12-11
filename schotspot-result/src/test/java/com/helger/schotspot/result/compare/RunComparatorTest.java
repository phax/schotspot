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
package com.helger.schotspot.result.compare;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.result.CSchotspotResultTestFiles;
import com.helger.schotspot.result.json.RunComparisonJson;
import com.helger.schotspot.result.markdown.RunComparisonMarkdownWriter;
import com.helger.schotspot.result.model.BenchmarkResult;
import com.helger.schotspot.result.model.ForkResult;
import com.helger.schotspot.result.model.HotspotRunResult;
import com.helger.schotspot.result.model.IterationResult;
import com.helger.schotspot.result.model.TargetBenchmarkResult;

/**
 * Test class for {@link RunComparator}.
 *
 * @author Philip Helger
 */
public final class RunComparatorTest
{
  /**
   * @return A copy of the result in which every measured iteration of the target takes three times
   *         as long.
   */
  @NonNull
  private static HotspotRunResult _getWithSlowerTarget (@NonNull final HotspotRunResult aResult,
                                                        @NonNull final String sTargetID)
  {
    final ICommonsList <TargetBenchmarkResult> aTargets = new CommonsArrayList <> ();
    for (final TargetBenchmarkResult aTarget : aResult.benchmark ().targets ())
    {
      if (!aTarget.target ().getID ().equals (sTargetID))
      {
        aTargets.add (aTarget);
        continue;
      }
      final ICommonsList <ForkResult> aForks = new CommonsArrayList <> ();
      for (final ForkResult aFork : aTarget.forks ())
      {
        final ICommonsList <IterationResult> aIterations = new CommonsArrayList <> ();
        for (final IterationResult aIt : aFork.iterations ())
          aIterations.add (new IterationResult (aIt.passes (),
                                                aIt.nanosPerPass () * 3,
                                                aIt.allocatedBytesPerPass (),
                                                aIt.gcCount (),
                                                aIt.gcMillis (),
                                                aIt.documentNanosPerPass ()));
        aForks.add (new ForkResult (aFork.target (),
                                    aFork.forkIndex (),
                                    aFork.errorMessage (),
                                    aFork.setupNanos (),
                                    aFork.firstPassNanos (),
                                    aFork.warmupIterations (),
                                    aFork.warmupSteady (),
                                    aIterations,
                                    aFork.documents (),
                                    aFork.outputStable ()));
      }
      aTargets.add (new TargetBenchmarkResult (aTarget.target (), aForks));
    }
    return new HotspotRunResult (aResult.formatVersion (),
                                 aResult.toolVersion (),
                                 aResult.startedAt (),
                                 aResult.schematronPath (),
                                 aResult.schematronSha256 (),
                                 aResult.queryBinding (),
                                 aResult.documents (),
                                 aResult.environment (),
                                 aResult.settings (),
                                 new BenchmarkResult (aTargets),
                                 aResult.profiles (),
                                 aResult.fidelity (),
                                 aResult.profilerLimitations (),
                                 aResult.notes ());
  }

  @Test
  public void testCompareWithItself ()
  {
    final HotspotRunResult aResult = CSchotspotResultTestFiles.readSimpleQuick ();
    final RunComparison aComparison = RunComparator.compare (aResult, aResult);
    assertTrue (aComparison.comparabilityNotes ().toString (), aComparison.comparabilityNotes ().isEmpty ());
    assertFalse (aComparison.hasRegression ());
    assertEquals (4, aComparison.targets ().size ());
    for (final RunComparison.TargetDelta aDelta : aComparison.targets ())
      assertEquals (EChangeVerdict.NO_SIGNIFICANT_CHANGE, aDelta.verdict ());
    assertTrue (aComparison.outputChanges ().isEmpty ());
    assertEquals (2, aComparison.profiles ().size ());
    for (final RunComparison.ProfileDelta aProfile : aComparison.profiles ())
      assertTrue (aProfile.changedExpressions ().isEmpty ());
    assertTrue (RunComparisonMarkdownWriter.getAsMarkdown (aComparison).contains ("no-significant-change"));
    assertFalse (RunComparisonJson.getAsJson (aComparison).getAsBoolean ("regression"));
  }

  @Test
  public void testRegression ()
  {
    final HotspotRunResult aBaseline = CSchotspotResultTestFiles.readSimpleQuick ();
    final HotspotRunResult aCurrent = _getWithSlowerTarget (aBaseline, "iso:phoxtrot");
    final RunComparison aComparison = RunComparator.compare (aBaseline, aCurrent);
    assertTrue (aComparison.hasRegression ());
    for (final RunComparison.TargetDelta aDelta : aComparison.targets ())
      if (aDelta.targetID ().equals ("iso:phoxtrot"))
      {
        assertEquals (EChangeVerdict.SLOWER, aDelta.verdict ());
        assertEquals (2.0, aDelta.getRelativeChange (), 1e-9);
      }
      else
        assertEquals (EChangeVerdict.NO_SIGNIFICANT_CHANGE, aDelta.verdict ());
    // The other direction is faster
    assertEquals (EChangeVerdict.FASTER,
                  RunComparator.compare (aCurrent, aBaseline)
                               .targets ()
                               .findFirst (x -> x.targetID ().equals ("iso:phoxtrot"))
                               .verdict ());
    assertTrue (RunComparisonJson.getAsJson (aComparison).getAsBoolean ("regression"));
  }
}
