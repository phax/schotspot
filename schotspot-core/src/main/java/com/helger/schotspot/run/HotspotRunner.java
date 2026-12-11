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
import com.helger.schematron.preprocess.SchematronPreprocessException;
import com.helger.schotspot.CSchotspotVersion;
import com.helger.schotspot.bench.DefaultBenchmarkHarness;
import com.helger.schotspot.bench.ForkWorkload;
import com.helger.schotspot.bench.IBenchmarkHarness;
import com.helger.schotspot.bench.ProcessForkExecutor;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.profile.ExpressionProfiler;
import com.helger.schotspot.result.CSchotspotResult;
import com.helger.schotspot.result.analysis.FidelityChecker;
import com.helger.schotspot.result.model.BenchmarkResult;
import com.helger.schotspot.result.model.DocumentInfo;
import com.helger.schotspot.result.model.FidelityResult;
import com.helger.schotspot.result.model.HotspotRunResult;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.result.model.TargetBenchmarkResult;
import com.helger.schotspot.result.util.DigestHelper;
import com.helger.schotspot.schematron.SchematronModel;

/**
 * Runs everything for one Schematron and its documents: the end-to-end benchmark of all selected
 * targets (in forked JVMs), the per-expression profile of every selected dispatch style (in this
 * JVM, after the benchmark), and the fidelity check of each profile against a real pipeline. The
 * warnings are not part of the result; they are derived from it with
 * {@link com.helger.schotspot.result.analysis.ResultAnalyzer}.
 *
 * @author Philip Helger
 */
@Immutable
public final class HotspotRunner
{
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
   * Compare the profile with a pipeline of the same style: from the benchmark (Saxon preferred), or
   * from a single validation with Saxon in this JVM.
   */
  @NonNull
  private static FidelityResult _checkFidelity (@NonNull final EDispatchStyle eStyle,
                                                @NonNull final ProfileResult aProfile,
                                                @Nullable final BenchmarkResult aBenchmark,
                                                @NonNull final File aSchematronFile,
                                                @NonNull final List <File> aXmlFiles,
                                                @NonNull final List <String> aDocumentNames)
  {
    if (aBenchmark != null)
      for (final EXsltProcessor eProcessor : EXsltProcessor.values ())
      {
        // Saxon first (enum order)
        final TargetBenchmarkResult aReference = aBenchmark.getTargetResult (new BenchmarkTarget (eStyle,
                                                                                                  eProcessor).getID ());
        if (aReference != null && aReference.getDocumentOutputs () != null)
          return FidelityChecker.compare (aProfile,
                                          aReference.target ().getID (),
                                          aReference.getDocumentOutputs (),
                                          aDocumentNames);
      }

    final BenchmarkTarget aTarget = new BenchmarkTarget (eStyle, EXsltProcessor.SAXON);
    try
    {
      return FidelityChecker.compare (aProfile,
                                      aTarget.getID (),
                                      ForkWorkload.validateOnce (aSchematronFile, aXmlFiles, aTarget),
                                      aDocumentNames);
    }
    catch (final RuntimeException ex)
    {
      return new FidelityResult (eStyle.getAsResultStyle (),
                                 aTarget.getID (),
                                 new CommonsArrayList <> (),
                                 "The reference pipeline could not run: " + ex.getMessage ());
    }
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

    BenchmarkResult aBenchmark = null;
    if (aSettings.isBenchmarkEnabled ())
    {
      final ICommonsList <BenchmarkTarget> aTargets = BenchmarkTarget.getAllCombinations (aSettings.getAllStyles (),
                                                                                         aSettings.getAllProcessors ());
      if (aListener != null)
        aListener.onPhase ("Benchmark of " + aTargets.size () + " target(s)");
      aBenchmark = m_aHarness.run (aSchematronFile, aXmlFiles, aTargets, aSettings.benchmarkSettings (), aListener);
    }

    // Only what cannot be derived from the data
    final ICommonsList <String> aNotes = new CommonsArrayList <> ();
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
          aFidelity.add (_checkFidelity (eStyle, aProfile, aBenchmark, aSchematronFile, aXmlFiles, aDocumentNames));
        }
        catch (final RuntimeException ex)
        {
          aNotes.add ("[profile " + eStyle.getID () + "] the profile failed: " + ex.getClass ().getName () + ": " + ex.getMessage ());
        }
      }

    return new HotspotRunResult (CSchotspotResult.FORMAT_VERSION,
                                 CSchotspotVersion.BUILD_VERSION,
                                 sStartedAt,
                                 aSchematronFile.getPath (),
                                 sSchematronSha256,
                                 aModel.getQueryBinding ().getID (),
                                 aDocuments,
                                 EnvironmentInfoCreator.createCurrent (aSettings.isBenchmarkEnabled () &&
                                                                       aSettings.benchmarkSettings ().isForkJvm ()
                                                                                                                   ? new ProcessForkExecutor (aSettings.benchmarkSettings ()).getAllChildJvmArgs ()
                                                                                                                   : null),
                                 aSettings.getAsRunSettingsInfo (),
                                 aBenchmark,
                                 aProfiles,
                                 aFidelity,
                                 aModel.getAllProfilerLimitations (),
                                 aNotes);
  }
}
