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
package com.helger.schotspot.run;

import java.io.File;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schematron.exchange.SchematronReadException;
import com.helger.schotspot.CSchotspotVersion;
import com.helger.schotspot.bench.BenchmarkResult;
import com.helger.schotspot.bench.DefaultBenchmarkHarness;
import com.helger.schotspot.bench.ForkWorkload;
import com.helger.schotspot.bench.IBenchmarkHarness;
import com.helger.schotspot.bench.ProcessForkExecutor;
import com.helger.schotspot.bench.SampleStatistics;
import com.helger.schotspot.bench.TargetBenchmarkResult;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.profile.DocumentProfile;
import com.helger.schotspot.profile.ExpressionProfiler;
import com.helger.schotspot.profile.ProfileResult;
import com.helger.schotspot.result.FormatHelper;
import com.helger.schotspot.run.FidelityResult.DocumentFidelity;
import com.helger.schotspot.schematron.SchematronModel;
import com.helger.schotspot.svrl.DigestHelper;
import com.helger.schotspot.svrl.SvrlSummary;
import com.helger.schematron.preprocess.SchematronPreprocessException;

/**
 * Runs everything for one Schematron and its documents: the end-to-end benchmark of all selected
 * targets (in forked JVMs), the per-expression profile of every selected dispatch style (in this
 * JVM, after the benchmark), and the fidelity check of each profile against a real pipeline.
 *
 * @author Philip Helger
 */
@Immutable
public final class HotspotRunner
{
  /** Relative half width of the confidence interval above which a warning is given */
  public static final double WARN_CI_HALF_WIDTH = 0.05;
  /** Spread of the fork medians above which a warning is given */
  public static final double WARN_FORK_SPREAD = 0.05;
  /** Drift of the measured iterations of a fork above which a warning is given */
  public static final double WARN_MEASUREMENT_DRIFT = 0.05;
  /** Share of garbage collection time above which a warning is given */
  public static final double WARN_GC_SHARE = 0.10;

  private final IBenchmarkHarness m_aHarness;

  /**
   * Create a runner with the {@link DefaultBenchmarkHarness}.
   */
  public HotspotRunner ()
  {
    this (new DefaultBenchmarkHarness ());
  }

  /**
   * @param aHarness
   *        The benchmark harness to use. May not be <code>null</code>.
   */
  public HotspotRunner (@NonNull final IBenchmarkHarness aHarness)
  {
    ValueEnforcer.notNull (aHarness, "Harness");
    m_aHarness = aHarness;
  }

  /**
   * Compare two sorted lists as multisets.
   *
   * @return The elements of the first list that the second does not contain (with multiplicity).
   */
  @NonNull
  private static ICommonsList <String> _getMissing (@NonNull final List <String> aSortedA,
                                                    @NonNull final List <String> aSortedB)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    int i = 0;
    int j = 0;
    while (i < aSortedA.size ())
    {
      if (j >= aSortedB.size ())
      {
        ret.add (aSortedA.get (i++));
        continue;
      }
      final int nCmp = aSortedA.get (i).compareTo (aSortedB.get (j));
      if (nCmp == 0)
      {
        i++;
        j++;
      }
      else
        if (nCmp < 0)
          ret.add (aSortedA.get (i++));
        else
          j++;
    }
    return ret;
  }

  /**
   * Compare the profile of a style with the output of a real pipeline.
   *
   * @param aProfile
   *        The profile. May not be <code>null</code>.
   * @param sReferenceTargetID
   *        The pipeline. May not be <code>null</code>.
   * @param aOutputs
   *        The output of the pipeline per document. May not be <code>null</code>.
   * @param aDocumentNames
   *        The document names. May not be <code>null</code>.
   * @return The fidelity. Never <code>null</code>.
   */
  @NonNull
  public static FidelityResult compareWithPipeline (@NonNull final ProfileResult aProfile,
                                                    @NonNull final String sReferenceTargetID,
                                                    @NonNull final List <SvrlSummary> aOutputs,
                                                    @NonNull final List <String> aDocumentNames)
  {
    final ICommonsList <DocumentFidelity> aDocs = new CommonsArrayList <> ();
    for (int i = 0; i < Math.min (aOutputs.size (), aProfile.documents ().size ()); ++i)
    {
      final SvrlSummary aPipeline = aOutputs.get (i);
      final DocumentProfile aDocProfile = aProfile.documents ().get (i);
      final String sName = i < aDocumentNames.size () ? aDocumentNames.get (i) : aDocProfile.documentName ();
      if (!aPipeline.isSuccess ())
      {
        // The pipeline failed with a runtime error; the profiler must have seen an error too
        final boolean bEqual = aDocProfile.errorMessage () != null;
        aDocs.add (new DocumentFidelity (sName,
                                         bEqual,
                                         new CommonsArrayList <> (),
                                         new CommonsArrayList <> (),
                                         "The pipeline failed: " +
                                                                    aPipeline.errorMessage () +
                                                                    (bEqual ? "" : "; the profiler had no error")));
        continue;
      }
      final ICommonsList <String> aPipelineIDs = SvrlSummary.getNormalisedIDs (aPipeline.resultIDs ());
      final ICommonsList <String> aProfileIDs = SvrlSummary.getNormalisedIDs (aDocProfile.firedResults ());
      final ICommonsList <String> aMissing = _getMissing (aPipelineIDs, aProfileIDs);
      final ICommonsList <String> aExtra = _getMissing (aProfileIDs, aPipelineIDs);
      aDocs.add (new DocumentFidelity (sName,
                                       aMissing.isEmpty () && aExtra.isEmpty (),
                                       aMissing,
                                       aExtra,
                                       aDocProfile.errorMessage () == null ? null
                                                                           : "Profiler evaluation error: " +
                                                                             aDocProfile.errorMessage ()));
    }
    return new FidelityResult (aProfile.style (), sReferenceTargetID, aDocs, null);
  }

  /**
   * @return The output of a pipeline of the style: from the benchmark (Saxon preferred) or from a
   *         single validation with Saxon in this JVM.
   */
  @NonNull
  private static FidelityResult _checkFidelity (@NonNull final ProfileResult aProfile,
                                                @Nullable final BenchmarkResult aBenchmark,
                                                @NonNull final File aSchematronFile,
                                                @NonNull final List <File> aXmlFiles,
                                                @NonNull final List <String> aDocumentNames)
  {
    final EDispatchStyle eStyle = aProfile.style ();
    if (aBenchmark != null)
    {
      final ICommonsList <TargetBenchmarkResult> aCandidates = aBenchmark.targets ()
                                                                         .getAll (x -> x.target ().style () == eStyle &&
                                                                                       x.getDocumentOutputs () != null);
      // Saxon first
      aCandidates.sort ( (a, b) -> Integer.compare (a.target ().processor ().ordinal (),
                                                    b.target ().processor ().ordinal ()));
      final TargetBenchmarkResult aReference = aCandidates.getFirstOrNull ();
      if (aReference != null)
        return compareWithPipeline (aProfile, aReference.target ().getID (), aReference.getDocumentOutputs (), aDocumentNames);
    }

    final BenchmarkTarget aTarget = new BenchmarkTarget (eStyle, EXsltProcessor.SAXON);
    try
    {
      return compareWithPipeline (aProfile,
                                  aTarget.getID (),
                                  ForkWorkload.validateOnce (aSchematronFile, aXmlFiles, aTarget),
                                  aDocumentNames);
    }
    catch (final RuntimeException ex)
    {
      return new FidelityResult (eStyle,
                                 aTarget.getID (),
                                 new CommonsArrayList <> (),
                                 "The reference pipeline could not run: " + ex.getMessage ());
    }
  }

  private static void _addBenchmarkWarnings (@NonNull final BenchmarkResult aBenchmark,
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
      if (aStats.getRelativeCiHalfWidth () > WARN_CI_HALF_WIDTH)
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
      if (aTarget.getMaxMeasurementDrift () > WARN_MEASUREMENT_DRIFT)
        aWarnings.add (sPrefix +
                       "the measured iterations still drift by up to " +
                       FormatHelper.getPercent (aTarget.getMaxMeasurementDrift ()) +
                       " (first against second half): either the JVM was not warm yet (consider more warm-up iterations) or the load of the machine changed");
      if (aTarget.getForkSpread () > WARN_FORK_SPREAD)
        aWarnings.add (sPrefix +
                       "the forks differ by " +
                       FormatHelper.getPercent (aTarget.getForkSpread ()) +
                       "; the result depends on the JVM run, consider more forks");
      if (aTarget.getGcTimeShare () > WARN_GC_SHARE)
        aWarnings.add (sPrefix +
                       FormatHelper.getPercent (aTarget.getGcTimeShare ()) +
                       " of the measured time was garbage collection; consider a larger heap");
    }
    for (final String sDiff : aBenchmark.getAllOutputDifferences (aDocumentNames))
      aWarnings.add ("Output difference: " + sDiff);
  }

  /**
   * Run the benchmark and the profiles.
   *
   * @param aSchematronFile
   *        The Schematron. May not be <code>null</code>.
   * @param aXmlFiles
   *        The documents, at least one. May not be <code>null</code>.
   * @param aSettings
   *        The settings. May not be <code>null</code>.
   * @param aListener
   *        An optional progress listener. May be <code>null</code>.
   * @return The result. Never <code>null</code>.
   * @throws IOException
   *         If a file cannot be read
   * @throws SchematronReadException
   *         If the Schematron cannot be read
   * @throws SchematronPreprocessException
   *         If the Schematron cannot be preprocessed
   */
  @NonNull
  public HotspotRunResult run (@NonNull final File aSchematronFile,
                               @NonNull final List <File> aXmlFiles,
                               @NonNull final HotspotSettings aSettings,
                               @Nullable final IHotspotProgressListener aListener) throws IOException,
                                                                                    SchematronReadException,
                                                                                    SchematronPreprocessException
  {
    ValueEnforcer.notNull (aSchematronFile, "SchematronFile");
    ValueEnforcer.notEmptyNoNullValue (aXmlFiles, "XmlFiles");
    ValueEnforcer.notNull (aSettings, "Settings");

    final String sStartedAt = OffsetDateTime.now ().truncatedTo (ChronoUnit.SECONDS).toString ();
    final ICommonsList <DocumentInfo> aDocuments = new CommonsArrayList <> ();
    for (final File aFile : aXmlFiles)
      aDocuments.add (DocumentInfo.create (aFile));
    final ICommonsList <String> aDocumentNames = aDocuments.getAllMapped (DocumentInfo::name);
    final String sSchematronSha256 = DigestHelper.getDigest (aSchematronFile);

    if (aListener != null)
      aListener.onPhase ("Reading the Schematron");
    final SchematronModel aModel = SchematronModel.create (aSchematronFile);

    final ICommonsList <String> aWarnings = new CommonsArrayList <> ();
    if (aSettings.isQuick ())
      aWarnings.add ("Quick mode: fewer forks and iterations, the numbers are less reliable");
    if (aSettings.isBenchmarkEnabled () && !aSettings.benchmarkSettings ().isForkJvm ())
      aWarnings.add ("The benchmark ran in a single JVM without forks: the numbers are not comparable");

    BenchmarkResult aBenchmark = null;
    if (aSettings.isBenchmarkEnabled ())
    {
      final ICommonsList <BenchmarkTarget> aTargets = BenchmarkTarget.getAllCombinations (aSettings.getAllStyles (),
                                                                                         aSettings.getAllProcessors ());
      if (aListener != null)
        aListener.onPhase ("Benchmark of " + aTargets.size () + " target(s)");
      aBenchmark = m_aHarness.run (aSchematronFile, aXmlFiles, aTargets, aSettings.benchmarkSettings (), aListener);
      _addBenchmarkWarnings (aBenchmark, aDocumentNames, aWarnings);
    }

    final ICommonsList <ProfileResult> aProfiles = new CommonsArrayList <> ();
    final ICommonsList <FidelityResult> aFidelity = new CommonsArrayList <> ();
    if (aSettings.isProfileEnabled ())
      for (final EDispatchStyle eStyle : aSettings.getAllStyles ())
      {
        if (aListener != null)
          aListener.onPhase ("Profile of the expressions (" + eStyle.getDisplayName () + " on phoxtrot)");
        try
        {
          final ProfileResult aProfile = new ExpressionProfiler (aModel,
                                                                 eStyle,
                                                                 aSettings.profileSettings ().isMeasureAllocation ())
                                                                                                                     .profile (aXmlFiles,
                                                                                                                               aSettings.profileSettings ()
                                                                                                                                        .getWarmupMillis (),
                                                                                                                               aSettings.profileSettings ()
                                                                                                                                        .getMeasuredRounds ());
          aProfiles.add (aProfile);
          if (!aProfile.isDeterministic ())
            aWarnings.add ("[profile " + eStyle.getID () + "] steps or evaluations differ between the measured rounds");
          final FidelityResult aCheck = _checkFidelity (aProfile, aBenchmark, aSchematronFile, aXmlFiles, aDocumentNames);
          aFidelity.add (aCheck);
          if (!aCheck.isFaithful ())
            aWarnings.add ("[profile " +
                           eStyle.getID () +
                           "] the profile does not reproduce the results of " +
                           (aCheck.referenceTargetID () != null ? aCheck.referenceTargetID () : "the pipeline") +
                           "; its cost numbers are not reliable");
        }
        catch (final RuntimeException ex)
        {
          aWarnings.add ("[profile " + eStyle.getID () + "] the profile failed: " + ex.getClass ().getName () + ": " + ex.getMessage ());
        }
      }

    final RunSettingsInfo aSettingsInfo = RunSettingsInfo.of (aSettings);
    final EnvironmentInfo aEnvironment = EnvironmentInfo.createCurrent (aSettings.isBenchmarkEnabled () &&
                                                                        aSettings.benchmarkSettings ().isForkJvm ()
                                                                                                                    ? new ProcessForkExecutor (aSettings.benchmarkSettings ()).getAllChildJvmArgs ()
                                                                                                                    : null);
    return new HotspotRunResult (HotspotRunResult.CURRENT_FORMAT_VERSION,
                                 CSchotspotVersion.BUILD_VERSION,
                                 sStartedAt,
                                 aSchematronFile.getPath (),
                                 sSchematronSha256,
                                 aModel.getQueryBinding ().getID (),
                                 aDocuments,
                                 aEnvironment,
                                 aSettingsInfo,
                                 aBenchmark,
                                 aProfiles,
                                 aFidelity,
                                 aModel.getAllProfilerLimitations (),
                                 aWarnings);
  }
}
