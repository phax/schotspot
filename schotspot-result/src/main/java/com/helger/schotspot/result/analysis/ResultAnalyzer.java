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
package com.helger.schotspot.result.analysis;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.result.model.BenchmarkResult;
import com.helger.schotspot.result.model.DocumentProfile;
import com.helger.schotspot.result.model.HotspotRunResult;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.result.model.RunSettingsInfo;
import com.helger.schotspot.result.model.TargetBenchmarkResult;
import com.helger.schotspot.result.stats.SampleStatistics;
import com.helger.schotspot.result.util.FormatHelper;

/**
 * Derives the warnings of a run from its data: everything that makes the numbers less reliable
 * (settings, warm-up, noise, drift, fork spread, garbage collection, differing outputs, profiles
 * that are not deterministic, failed or have expressions that could not be measured), followed by
 * the notes of the run. The thresholds can be changed; warnings are never stored as truth in a result, so a result
 * can be analysed again with other thresholds.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public final class ResultAnalyzer
{
  /** Default: relative half width of the confidence interval above which a warning is given */
  public static final double DEFAULT_MAX_CI_HALF_WIDTH = 0.05;
  /** Default: spread of the fork medians above which a warning is given */
  public static final double DEFAULT_MAX_FORK_SPREAD = 0.05;
  /** Default: drift of the measured iterations of a fork above which a warning is given */
  public static final double DEFAULT_MAX_MEASUREMENT_DRIFT = 0.05;
  /** Default: share of garbage collection time above which a warning is given */
  public static final double DEFAULT_MAX_GC_SHARE = 0.10;

  private double m_dMaxCiHalfWidth = DEFAULT_MAX_CI_HALF_WIDTH;
  private double m_dMaxForkSpread = DEFAULT_MAX_FORK_SPREAD;
  private double m_dMaxMeasurementDrift = DEFAULT_MAX_MEASUREMENT_DRIFT;
  private double m_dMaxGcShare = DEFAULT_MAX_GC_SHARE;

  public ResultAnalyzer ()
  {}

  public double getMaxCiHalfWidth ()
  {
    return m_dMaxCiHalfWidth;
  }

  @NonNull
  public ResultAnalyzer setMaxCiHalfWidth (final double dMaxCiHalfWidth)
  {
    ValueEnforcer.isTrue (dMaxCiHalfWidth >= 0, "MaxCiHalfWidth must be >= 0");
    m_dMaxCiHalfWidth = dMaxCiHalfWidth;
    return this;
  }

  public double getMaxForkSpread ()
  {
    return m_dMaxForkSpread;
  }

  @NonNull
  public ResultAnalyzer setMaxForkSpread (final double dMaxForkSpread)
  {
    ValueEnforcer.isTrue (dMaxForkSpread >= 0, "MaxForkSpread must be >= 0");
    m_dMaxForkSpread = dMaxForkSpread;
    return this;
  }

  public double getMaxMeasurementDrift ()
  {
    return m_dMaxMeasurementDrift;
  }

  @NonNull
  public ResultAnalyzer setMaxMeasurementDrift (final double dMaxMeasurementDrift)
  {
    ValueEnforcer.isTrue (dMaxMeasurementDrift >= 0, "MaxMeasurementDrift must be >= 0");
    m_dMaxMeasurementDrift = dMaxMeasurementDrift;
    return this;
  }

  public double getMaxGcShare ()
  {
    return m_dMaxGcShare;
  }

  @NonNull
  public ResultAnalyzer setMaxGcShare (final double dMaxGcShare)
  {
    ValueEnforcer.isTrue (dMaxGcShare >= 0, "MaxGcShare must be >= 0");
    m_dMaxGcShare = dMaxGcShare;
    return this;
  }

  private void _addBenchmarkWarnings (@NonNull final BenchmarkResult aBenchmark,
                                      @NonNull final ICommonsList <String> aDocumentNames,
                                      @NonNull final ICommonsList <String> aWarnings)
  {
    for (final TargetBenchmarkResult aTarget : aBenchmark.targets ())
    {
      final String sPrefix = "[" + aTarget.target ().getID () + "] ";
      for (final String sError : aTarget.getAllErrorMessages ())
        aWarnings.add (sPrefix + sError);
      if (!aTarget.hasMeasurements ())
        continue;
      if (!aTarget.isWarmupSteadyInAllForks ())
        aWarnings.add (sPrefix + "the warm-up did not reach a steady state in every fork; consider more warm-up iterations");
      final SampleStatistics aStats = aTarget.getPassStatistics ();
      if (aStats.getRelativeCiHalfWidth () > m_dMaxCiHalfWidth)
        aWarnings.add (sPrefix +
                       "the confidence interval is +/- " +
                       FormatHelper.getPercent (aStats.getRelativeCiHalfWidth ()) +
                       " of the median; the machine is noisy or more iterations are needed");
      if (aStats.ciConfidence () < SampleStatistics.DEFAULT_CONFIDENCE)
        aWarnings.add (sPrefix +
                       "only " +
                       aStats.count () +
                       " measured iterations: the interval is the full range with a confidence of " +
                       FormatHelper.getPercent (aStats.ciConfidence ()));
      if (aTarget.getMaxMeasurementDrift () > m_dMaxMeasurementDrift)
        aWarnings.add (sPrefix +
                       "the measured iterations still drift by up to " +
                       FormatHelper.getPercent (aTarget.getMaxMeasurementDrift ()) +
                       " (first against second half): either the JVM was not warm yet (consider more warm-up iterations) or the load of the machine changed");
      if (aTarget.getForkSpread () > m_dMaxForkSpread)
        aWarnings.add (sPrefix +
                       "the forks differ by " +
                       FormatHelper.getPercent (aTarget.getForkSpread ()) +
                       "; the result depends on the JVM run, consider more forks");
      if (aTarget.getGcTimeShare () > m_dMaxGcShare)
        aWarnings.add (sPrefix +
                       FormatHelper.getPercent (aTarget.getGcTimeShare ()) +
                       " of the measured time was garbage collection; consider a larger heap");
    }
    for (final String sDiff : aBenchmark.getAllOutputDifferences (aDocumentNames))
      aWarnings.add ("Output difference: " + sDiff);
  }

  /**
   * @param aResult
   *        The result. May not be <code>null</code>.
   * @return All warnings of the result, followed by its notes. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllWarnings (@NonNull final HotspotRunResult aResult)
  {
    ValueEnforcer.notNull (aResult, "Result");

    final ICommonsList <String> ret = new CommonsArrayList <> ();
    final RunSettingsInfo aSettings = aResult.settings ();
    if (aSettings.quick ())
      ret.add ("Quick mode: fewer forks and iterations, the numbers are less reliable");
    if (aSettings.benchmarkEnabled () && !aSettings.forkJvm ())
      ret.add ("The benchmark ran in a single JVM without forks: the numbers are not comparable");
    if (aResult.benchmark () != null)
      _addBenchmarkWarnings (aResult.benchmark (), aResult.getAllDocumentNames (), ret);
    for (final ProfileResult aProfile : aResult.profiles ())
    {
      final String sPrefix = "[profile " + aProfile.style ().id () + "] ";
      if (!aProfile.isDeterministic ())
        ret.add (sPrefix + "steps or evaluations differ between the measured rounds");
      for (final DocumentProfile aDoc : aProfile.documents ())
        if (aDoc.errorMessage () != null)
          ret.add (sPrefix + "the validation of '" + aDoc.documentName () + "' failed: " + aDoc.errorMessage ());
      final int nUnmeasured = aProfile.expressions ().getCount (x -> x.errorMessage () != null);
      if (nUnmeasured > 0)
        ret.add (sPrefix + nUnmeasured + " Schematron expression(s) could not be measured, see the profile");
    }
    ret.addAll (aResult.notes ());
    return ret;
  }
}
