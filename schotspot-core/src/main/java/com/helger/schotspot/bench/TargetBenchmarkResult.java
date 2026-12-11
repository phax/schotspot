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

import java.util.function.ToLongFunction;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.svrl.SvrlSummary;

/**
 * All forks of one target and the statistics derived from them. Only the raw fork results are
 * stored; every statistic is computed from them, so a result read back from JSON gives the same
 * numbers.
 *
 * @param target
 *        The target. Never <code>null</code>.
 * @param forks
 *        The forks in the order they ran. Never <code>null</code>.
 * @author Philip Helger
 */
public record TargetBenchmarkResult (@NonNull BenchmarkTarget target, @NonNull ICommonsList <ForkResult> forks)
{
  public TargetBenchmarkResult
  {
    ValueEnforcer.notNull (target, "Target");
    ValueEnforcer.notNull (forks, "Forks");
    forks = new CommonsArrayList <> (forks);
  }

  /**
   * @return The successful forks. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ForkResult> getAllSuccessfulForks ()
  {
    return forks.getAll (ForkResult::isSuccess);
  }

  /**
   * @return <code>true</code> if at least one fork produced measurements.
   */
  public boolean hasMeasurements ()
  {
    return forks.containsAny (ForkResult::isSuccess);
  }

  /**
   * @return The error messages of the failed forks. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllErrorMessages ()
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    for (final ForkResult aFork : forks)
      if (aFork.errorMessage () != null)
        ret.add ("Fork " + (aFork.forkIndex () + 1) + ": " + aFork.errorMessage ());
    return ret;
  }

  @NonNull
  private SampleStatistics _getIterationStatistics (@NonNull final ToLongFunction <IterationResult> aGetter)
  {
    final ICommonsList <ForkResult> aForks = getAllSuccessfulForks ();
    int nCount = 0;
    for (final ForkResult aFork : aForks)
      nCount += aFork.iterations ().size ();
    final long [] aValues = new long [nCount];
    int nIndex = 0;
    for (final ForkResult aFork : aForks)
      for (final IterationResult aIteration : aFork.iterations ())
        aValues[nIndex++] = aGetter.applyAsLong (aIteration);
    return SampleStatistics.of (aValues);
  }

  /**
   * @return The statistics of the time of one pass over all documents, over the measured iterations
   *         of all successful forks. This is the main number. Never <code>null</code>.
   */
  @NonNull
  public SampleStatistics getPassStatistics ()
  {
    return _getIterationStatistics (IterationResult::nanosPerPass);
  }

  /**
   * @param nDocumentIndex
   *        The 0-based index of the document.
   * @return The statistics of the time of one validation of the document. Never <code>null</code>.
   */
  @NonNull
  public SampleStatistics getDocumentStatistics (final int nDocumentIndex)
  {
    return _getIterationStatistics (x -> nDocumentIndex < x.documentNanosPerPass ().length ? x.documentNanosPerPass ()[nDocumentIndex]
                                                                                            : 0);
  }

  /**
   * @return The statistics of the bytes allocated per pass, or {@link SampleStatistics#EMPTY} if
   *         the JVM could not measure them. Never <code>null</code>.
   */
  @NonNull
  public SampleStatistics getAllocationStatistics ()
  {
    final SampleStatistics ret = _getIterationStatistics (IterationResult::allocatedBytesPerPass);
    return ret.min () < 0 ? SampleStatistics.EMPTY : ret;
  }

  /**
   * @return The statistics of the setup time (Schematron to XSLT and compilation) over all forks
   *         that got that far. Never <code>null</code>.
   */
  @NonNull
  public SampleStatistics getSetupStatistics ()
  {
    final ICommonsList <ForkResult> aForks = getAllSuccessfulForks ();
    final long [] aValues = new long [aForks.size ()];
    for (int i = 0; i < aValues.length; ++i)
      aValues[i] = aForks.get (i).setupNanos ();
    return SampleStatistics.of (aValues);
  }

  /**
   * @return The statistics of the first (cold) pass over all documents. Never <code>null</code>.
   */
  @NonNull
  public SampleStatistics getFirstPassStatistics ()
  {
    final ICommonsList <ForkResult> aForks = getAllSuccessfulForks ();
    final long [] aValues = new long [aForks.size ()];
    for (int i = 0; i < aValues.length; ++i)
      aValues[i] = aForks.get (i).firstPassNanos ();
    return SampleStatistics.of (aValues);
  }

  /**
   * @return The median pass time of each successful fork. Never <code>null</code>.
   */
  public double @NonNull [] getForkMedians ()
  {
    final ICommonsList <ForkResult> aForks = getAllSuccessfulForks ();
    final double [] ret = new double [aForks.size ()];
    for (int i = 0; i < ret.length; ++i)
    {
      final long [] aValues = new long [aForks.get (i).iterations ().size ()];
      for (int j = 0; j < aValues.length; ++j)
        aValues[j] = aForks.get (i).iterations ().get (j).nanosPerPass ();
      ret[i] = SampleStatistics.of (aValues).median ();
    }
    return ret;
  }

  /**
   * @return The spread of the fork medians relative to the overall median, e.g. <code>0.03</code>
   *         if the fastest and the slowest fork differ by 3 %. A large value means that the result
   *         depends on the JVM run (JIT decisions, memory layout) and more forks are needed.
   *         <code>0</code> with less than two forks.
   */
  public double getForkSpread ()
  {
    final double [] aMedians = getForkMedians ();
    if (aMedians.length < 2)
      return 0;
    final SampleStatistics aStats = SampleStatistics.of (aMedians);
    final double dMedian = getPassStatistics ().median ();
    return dMedian == 0 ? 0 : (aStats.max () - aStats.min ()) / dMedian;
  }

  /**
   * @return The fraction of the measured time spent in garbage collection, as reported by the
   *         JVM. <code>0</code> without measurements.
   */
  public double getGcTimeShare ()
  {
    long nGcMillis = 0;
    double dTotalMillis = 0;
    for (final ForkResult aFork : getAllSuccessfulForks ())
      for (final IterationResult aIteration : aFork.iterations ())
      {
        nGcMillis += aIteration.gcMillis ();
        dTotalMillis += aIteration.nanosPerPass () * (double) aIteration.passes () / 1_000_000d;
      }
    return dTotalMillis <= 0 ? 0 : Math.min (1, nGcMillis / dTotalMillis);
  }

  /**
   * @return The largest drift of the measured iterations of a successful fork: the relative
   *         difference between the median of the first and of the second half of its iterations,
   *         e.g. <code>0.1</code> if the second half is 10 % faster or slower. A large value means
   *         that the measurement was not yet in a steady state. <code>0</code> with less than four
   *         iterations per fork.
   */
  public double getMaxMeasurementDrift ()
  {
    double ret = 0;
    for (final ForkResult aFork : getAllSuccessfulForks ())
    {
      final int nCount = aFork.iterations ().size ();
      if (nCount < 4)
        continue;
      final long [] aFirst = new long [nCount / 2];
      final long [] aSecond = new long [nCount - nCount / 2];
      for (int i = 0; i < nCount; ++i)
        if (i < aFirst.length)
          aFirst[i] = aFork.iterations ().get (i).nanosPerPass ();
        else
          aSecond[i - aFirst.length] = aFork.iterations ().get (i).nanosPerPass ();
      final double dSecond = SampleStatistics.of (aSecond).median ();
      if (dSecond > 0)
        ret = Math.max (ret, Math.abs (SampleStatistics.of (aFirst).median () - dSecond) / dSecond);
    }
    return ret;
  }

  /**
   * @return <code>true</code> if the warm-up reached the steady state in every successful fork.
   */
  public boolean isWarmupSteadyInAllForks ()
  {
    return getAllSuccessfulForks ().containsNone (x -> !x.warmupSteady ());
  }

  /**
   * @return <code>true</code> if every successful fork produced the same output before and after
   *         the measurement, and all forks produced the same output.
   */
  public boolean isOutputStable ()
  {
    final ICommonsList <ForkResult> aForks = getAllSuccessfulForks ();
    for (final ForkResult aFork : aForks)
      if (!aFork.outputStable () || !aFork.documents ().equals (aForks.getFirstOrNull ().documents ()))
        return false;
    return true;
  }

  /**
   * @return The output of the first validation of every document in the first successful fork, or
   *         <code>null</code> if no fork succeeded.
   */
  @Nullable
  @ReturnsMutableCopy
  public ICommonsList <SvrlSummary> getDocumentOutputs ()
  {
    final ForkResult aFirst = getAllSuccessfulForks ().getFirstOrNull ();
    return aFirst == null ? null : aFirst.documents ();
  }
}
