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

import java.util.Arrays;

import org.jspecify.annotations.NonNull;

import com.helger.base.enforce.ValueEnforcer;

/**
 * Descriptive statistics of a sample of measured values (e.g. nanoseconds per pass of the measured
 * iterations of all forks). The confidence interval is the distribution-free interval of the
 * median from order statistics, so no normal distribution is assumed. With few values the
 * requested confidence cannot be reached; then the interval is the whole range and
 * {@link #ciConfidence()} tells the confidence actually achieved.
 *
 * @param count
 *        Number of values.
 * @param min
 *        Smallest value.
 * @param max
 *        Largest value.
 * @param mean
 *        Arithmetic mean.
 * @param stdDev
 *        Sample standard deviation (<code>0</code> for less than two values).
 * @param median
 *        Median (mean of the two middle values for an even count).
 * @param mad
 *        Median absolute deviation from the median (unscaled).
 * @param ciLow
 *        Lower bound of the confidence interval of the median.
 * @param ciHigh
 *        Upper bound of the confidence interval of the median.
 * @param ciConfidence
 *        Confidence of the interval, e.g. <code>0.99</code>.
 * @author Philip Helger
 */
public record SampleStatistics (int count,
                                double min,
                                double max,
                                double mean,
                                double stdDev,
                                double median,
                                double mad,
                                double ciLow,
                                double ciHigh,
                                double ciConfidence)
{
  /** The confidence the interval of the median aims for */
  public static final double DEFAULT_CONFIDENCE = 0.99;

  /** The statistics of an empty sample */
  public static final SampleStatistics EMPTY = new SampleStatistics (0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

  private static double _median (final double @NonNull [] aSorted)
  {
    final int n = aSorted.length;
    return n % 2 == 1 ? aSorted[n / 2] : (aSorted[n / 2 - 1] + aSorted[n / 2]) / 2;
  }

  /**
   * @return The cumulative distribution P(X &le; k) of X ~ Binomial(n, 0.5) for k = 0..n-1,
   *         computed in log space so that large n do not underflow.
   */
  private static double @NonNull [] _getBinomialHalfCdf (final int n)
  {
    final double [] ret = new double [n + 1];
    // log of the binomial coefficient C(n, k), updated incrementally
    double dLogCoeff = 0;
    final double dLogHalfPowN = n * Math.log (0.5);
    double dSum = 0;
    for (int k = 0; k <= n; ++k)
    {
      if (k > 0)
        dLogCoeff += Math.log ((double) (n - k + 1) / k);
      dSum += Math.exp (dLogCoeff + dLogHalfPowN);
      ret[k] = Math.min (1, dSum);
    }
    return ret;
  }

  /**
   * @param n
   *        Number of values, &gt; 0.
   * @param dConfidence
   *        Requested confidence.
   * @return Two values: the 1-based rank j of the lower bound (the upper bound is n - j + 1) and
   *         the confidence achieved.
   */
  private static double @NonNull [] _getMedianCiRank (final int n, final double dConfidence)
  {
    final double [] aCdf = _getBinomialHalfCdf (n);
    int nBestJ = 1;
    double dBestCoverage = 1 - 2 * aCdf[0];
    // Coverage of [x(j), x(n-j+1)] = 1 - 2 * P(X <= j-1)
    for (int j = 1; j <= (n + 1) / 2; ++j)
    {
      final double dCoverage = 1 - 2 * aCdf[j - 1];
      if (dCoverage >= dConfidence)
      {
        nBestJ = j;
        dBestCoverage = dCoverage;
      }
      else
        break;
    }
    return new double [] { nBestJ, Math.max (0, dBestCoverage) };
  }

  /**
   * @param aValues
   *        The values. May not be <code>null</code>.
   * @return The statistics. Never <code>null</code>.
   */
  @NonNull
  public static SampleStatistics of (final double @NonNull [] aValues)
  {
    ValueEnforcer.notNull (aValues, "Values");
    final int n = aValues.length;
    if (n == 0)
      return EMPTY;

    final double [] aSorted = aValues.clone ();
    Arrays.sort (aSorted);
    double dSum = 0;
    for (final double d : aSorted)
      dSum += d;
    final double dMean = dSum / n;
    double dSquares = 0;
    for (final double d : aSorted)
      dSquares += (d - dMean) * (d - dMean);
    final double dStdDev = n > 1 ? Math.sqrt (dSquares / (n - 1)) : 0;
    final double dMedian = _median (aSorted);
    final double [] aDeviations = new double [n];
    for (int i = 0; i < n; ++i)
      aDeviations[i] = Math.abs (aSorted[i] - dMedian);
    Arrays.sort (aDeviations);

    final double [] aRank = _getMedianCiRank (n, DEFAULT_CONFIDENCE);
    final int j = (int) aRank[0];
    return new SampleStatistics (n,
                                 aSorted[0],
                                 aSorted[n - 1],
                                 dMean,
                                 dStdDev,
                                 dMedian,
                                 _median (aDeviations),
                                 aSorted[j - 1],
                                 aSorted[n - j],
                                 aRank[1]);
  }

  /**
   * @param aValues
   *        The values. May not be <code>null</code>.
   * @return The statistics. Never <code>null</code>.
   */
  @NonNull
  public static SampleStatistics of (final long @NonNull [] aValues)
  {
    ValueEnforcer.notNull (aValues, "Values");
    final double [] aDoubles = new double [aValues.length];
    for (int i = 0; i < aValues.length; ++i)
      aDoubles[i] = aValues[i];
    return of (aDoubles);
  }

  /**
   * @return The relative half width of the confidence interval, e.g. <code>0.02</code> for +/- 2 %
   *         around the median. <code>0</code> for a median of <code>0</code>.
   */
  public double getRelativeCiHalfWidth ()
  {
    return median == 0 ? 0 : (ciHigh - ciLow) / 2 / median;
  }

  /**
   * @param aOther
   *        The other statistics. May not be <code>null</code>.
   * @return <code>true</code> if the confidence intervals of the medians do not overlap, i.e. the
   *         difference is unlikely to be noise.
   */
  public boolean isSignificantlyDifferent (@NonNull final SampleStatistics aOther)
  {
    ValueEnforcer.notNull (aOther, "Other");
    return count > 0 && aOther.count > 0 && (ciHigh < aOther.ciLow || aOther.ciHigh < ciLow);
  }
}
