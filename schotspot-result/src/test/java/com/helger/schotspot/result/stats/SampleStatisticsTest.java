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
package com.helger.schotspot.result.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Test class for {@link SampleStatistics}.
 *
 * @author Philip Helger
 */
public final class SampleStatisticsTest
{
  private static final double DELTA = 1e-9;

  @Test
  public void testEmpty ()
  {
    final SampleStatistics aStats = SampleStatistics.of (new long [0]);
    assertEquals (0, aStats.count ());
    assertEquals (0, aStats.median (), DELTA);
  }

  @Test
  public void testSingle ()
  {
    final SampleStatistics aStats = SampleStatistics.of (new long [] { 7 });
    assertEquals (1, aStats.count ());
    assertEquals (7, aStats.median (), DELTA);
    assertEquals (7, aStats.ciLow (), DELTA);
    assertEquals (7, aStats.ciHigh (), DELTA);
    assertEquals (0, aStats.stdDev (), DELTA);
    assertEquals (0, aStats.ciConfidence (), DELTA);
  }

  @Test
  public void testBasics ()
  {
    final SampleStatistics aStats = SampleStatistics.of (new long [] { 5, 1, 4, 2, 3 });
    assertEquals (5, aStats.count ());
    assertEquals (1, aStats.min (), DELTA);
    assertEquals (5, aStats.max (), DELTA);
    assertEquals (3, aStats.mean (), DELTA);
    assertEquals (3, aStats.median (), DELTA);
    assertEquals (Math.sqrt (2.5), aStats.stdDev (), DELTA);
    // Deviations 2,1,0,1,2 -> median 1
    assertEquals (1, aStats.mad (), DELTA);
    // 5 values cannot reach 99 %: full range with 1 - 2 / 32
    assertEquals (1, aStats.ciLow (), DELTA);
    assertEquals (5, aStats.ciHigh (), DELTA);
    assertEquals (1 - 2 / 32d, aStats.ciConfidence (), DELTA);
  }

  @Test
  public void testEvenMedian ()
  {
    assertEquals (2.5, SampleStatistics.of (new long [] { 4, 1, 3, 2 }).median (), DELTA);
  }

  @Test
  public void testConfidenceIntervalNarrowsWithMoreValues ()
  {
    final long [] aValues = new long [100];
    for (int i = 0; i < aValues.length; ++i)
      aValues[i] = i + 1;
    final SampleStatistics aStats = SampleStatistics.of (aValues);
    assertTrue (aStats.ciConfidence () >= SampleStatistics.DEFAULT_CONFIDENCE);
    // For n = 100 the 99 % interval of the median is about the ranks 37 to 64
    assertTrue (aStats.ciLow () > 30 && aStats.ciLow () < 40);
    assertTrue (aStats.ciHigh () > 60 && aStats.ciHigh () < 70);
    assertEquals (aStats.ciLow () + aStats.ciHigh (), 101, DELTA);
  }

  @Test
  public void testLargeSampleDoesNotUnderflow ()
  {
    final long [] aValues = new long [5000];
    for (int i = 0; i < aValues.length; ++i)
      aValues[i] = 1000 + i % 7;
    final SampleStatistics aStats = SampleStatistics.of (aValues);
    assertTrue (aStats.ciConfidence () >= SampleStatistics.DEFAULT_CONFIDENCE);
    assertTrue (aStats.ciLow () <= aStats.median ());
    assertTrue (aStats.ciHigh () >= aStats.median ());
  }

  @Test
  public void testSignificance ()
  {
    final long [] a = new long [20];
    final long [] b = new long [20];
    final long [] c = new long [20];
    for (int i = 0; i < 20; ++i)
    {
      a[i] = 100 + i % 3;
      b[i] = 200 + i % 3;
      c[i] = 101 + i % 3;
    }
    final SampleStatistics aA = SampleStatistics.of (a);
    assertTrue (aA.isSignificantlyDifferent (SampleStatistics.of (b)));
    assertFalse (aA.isSignificantlyDifferent (SampleStatistics.of (c)));
    assertFalse (aA.isSignificantlyDifferent (SampleStatistics.EMPTY));
  }
}
