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
package com.helger.schotspot.cli;

import java.io.File;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Callable;

import org.jspecify.annotations.NonNull;

import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.io.file.FilenameHelper;
import com.helger.schotspot.bench.BenchmarkSettings;
import com.helger.schotspot.bench.ForkRequest;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.profile.ProfileSettings;
import com.helger.schotspot.result.analysis.ResultAnalyzer;
import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.markdown.HotspotMarkdownWriter;
import com.helger.schotspot.result.model.ForkResult;
import com.helger.schotspot.result.model.HotspotRunResult;
import com.helger.schotspot.result.model.TargetBenchmarkResult;
import com.helger.schotspot.result.stats.SampleStatistics;
import com.helger.schotspot.result.util.FormatHelper;
import com.helger.schotspot.run.HotspotRunner;
import com.helger.schotspot.run.HotspotSettings;
import com.helger.schotspot.run.IHotspotProgressListener;

import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/**
 * Command <code>run</code>: benchmark and profile a Schematron on documents and write the result as
 * JSON and Markdown.
 *
 * @author Philip Helger
 */
@Command (name = "run",
          mixinStandardHelpOptions = true,
          description = { "Measure the end-to-end validation time of a Schematron on Saxon and phoxtrot with the ISO skeleton and SchXslt2, profile every expression, and write the result as JSON (for comparisons) and Markdown.",
                          "Every target runs in fresh JVMs (forks) with time-based warm-up until the times are steady, then measured iterations; the forks of the targets are interleaved." })
public final class RunCommand implements Callable <Integer>
{
  private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern ("yyyyMMdd-HHmmss");

  @Spec
  CommandSpec m_aSpec;

  @Parameters (index = "0", paramLabel = "SCHEMATRON", description = "The Schematron file.")
  File m_aSchematron;

  @Parameters (index = "1..*", paramLabel = "XML", arity = "1..*", description = "The documents to validate: files or directories (searched recursively for *.xml).")
  List <File> m_aXmlPaths;

  @Option (names = { "-o", "--out" }, paramLabel = "DIR", defaultValue = "schotspot-results", description = "The output folder. Default: ${DEFAULT-VALUE}.")
  File m_aOutDir;

  @Option (names = "--name", paramLabel = "NAME", description = "The base name of the output files. Default: the Schematron name and a timestamp.")
  String m_sName;

  @Option (names = "--quick", description = "Quick overview: 1 fork, 2-4 warm-up and 5 measured iterations of 0.5 s, 1 s profile warm-up and 1 round. Less reliable numbers.")
  boolean m_bQuick;

  @Option (names = "--style", paramLabel = "STYLE", split = ",", description = "The dispatch styles to measure: iso, schxslt-xslt1, schxslt, schxslt2, pure-xslt. Default: iso, schxslt2.")
  List <EDispatchStyle> m_aStyles;

  @Option (names = "--processor", paramLabel = "PROCESSOR", split = ",", description = "The XSLT processors to measure: ${COMPLETION-CANDIDATES}. Default: all.")
  List <EXsltProcessor> m_aProcessors;

  @Option (names = "--no-benchmark", description = "Skip the end-to-end benchmark (only profile).")
  boolean m_bNoBenchmark;

  @Option (names = "--no-profile", description = "Skip the per-expression profile (only benchmark).")
  boolean m_bNoProfile;

  @Option (names = "--forks", paramLabel = "N", description = "Forks (fresh JVMs) per target. Default: " + BenchmarkSettings.DEFAULT_FORKS + " (quick: 1).")
  Integer m_aForks;

  @Option (names = "--warmup", paramLabel = "N", description = "Minimum warm-up iterations. Default: " + BenchmarkSettings.DEFAULT_WARMUP_ITERATIONS + " (quick: 2).")
  Integer m_aWarmup;

  @Option (names = "--max-warmup", paramLabel = "N", description = "Maximum warm-up iterations if the times are not steady. Default: " + BenchmarkSettings.DEFAULT_MAX_WARMUP_ITERATIONS + " (quick: 4).")
  Integer m_aMaxWarmup;

  @Option (names = "--iterations", paramLabel = "N", description = "Measured iterations per fork. Default: " + BenchmarkSettings.DEFAULT_MEASUREMENT_ITERATIONS + " (quick: 5).")
  Integer m_aIterations;

  @Option (names = "--iteration-ms", paramLabel = "MS", description = "Minimum duration of an iteration. Default: " + BenchmarkSettings.DEFAULT_ITERATION_MILLIS + " (quick: 500).")
  Long m_aIterationMillis;

  @Option (names = "--heap-mb", paramLabel = "MB", description = "Heap of the forked JVMs (-Xms and -Xmx). Default: the maximum heap of this JVM.")
  Integer m_aHeapMB;

  @Option (names = "--jvm-arg", paramLabel = "ARG", description = "An additional argument of the forked JVMs, e.g. -XX:+UseParallelGC. Repeatable.")
  List <String> m_aJvmArgs;

  @Option (names = "--fork-timeout-min", paramLabel = "MIN", description = "Timeout of one forked JVM. Default: " + BenchmarkSettings.DEFAULT_FORK_TIMEOUT_MINUTES + ".")
  Integer m_aForkTimeout;

  @Option (names = "--no-fork", description = "Run the benchmark in this JVM (debugging only - the numbers are not comparable).")
  boolean m_bNoFork;

  @Option (names = "--profile-warmup-ms", paramLabel = "MS", description = "Minimum warm-up of the profile. Default: " + ProfileSettings.DEFAULT_WARMUP_MILLIS + " (quick: 1000).")
  Long m_aProfileWarmup;

  @Option (names = "--profile-rounds", paramLabel = "N", description = "Measured rounds of the profile. Default: " + ProfileSettings.DEFAULT_MEASURED_ROUNDS + " (quick: 1).")
  Integer m_aProfileRounds;

  @NonNull
  private HotspotSettings _createSettings ()
  {
    final HotspotSettings ret = new HotspotSettings ().setQuick (m_bQuick)
                                                      .setBenchmarkEnabled (!m_bNoBenchmark)
                                                      .setProfileEnabled (!m_bNoProfile);
    if (m_aStyles != null && !m_aStyles.isEmpty ())
      ret.setStyles (m_aStyles);
    if (m_aProcessors != null && !m_aProcessors.isEmpty ())
      ret.setProcessors (m_aProcessors);
    final BenchmarkSettings aBench = ret.benchmarkSettings ();
    if (m_aForks != null)
      aBench.setForks (m_aForks.intValue ());
    if (m_aWarmup != null)
      aBench.setWarmupIterations (m_aWarmup.intValue ());
    if (m_aMaxWarmup != null)
      aBench.setMaxWarmupIterations (m_aMaxWarmup.intValue ());
    if (m_aIterations != null)
      aBench.setMeasurementIterations (m_aIterations.intValue ());
    if (m_aIterationMillis != null)
      aBench.setIterationMillis (m_aIterationMillis.longValue ());
    if (m_aHeapMB != null)
      aBench.setHeapMB (m_aHeapMB.intValue ());
    if (m_aJvmArgs != null)
      aBench.setJvmArgs (m_aJvmArgs);
    if (m_aForkTimeout != null)
      aBench.setForkTimeoutMinutes (m_aForkTimeout.intValue ());
    aBench.setForkJvm (!m_bNoFork);
    final ProfileSettings aProfile = ret.profileSettings ();
    if (m_aProfileWarmup != null)
      aProfile.setWarmupMillis (m_aProfileWarmup.longValue ());
    if (m_aProfileRounds != null)
      aProfile.setMeasuredRounds (m_aProfileRounds.intValue ());
    return ret;
  }

  public Integer call () throws Exception
  {
    final PrintWriter aOut = m_aSpec.commandLine ().getOut ();
    final PrintWriter aErr = m_aSpec.commandLine ().getErr ();

    if (!m_aSchematron.isFile ())
    {
      aErr.println ("[error] The Schematron '" + m_aSchematron + "' does not exist");
      aErr.flush ();
      return Integer.valueOf (SchotspotCli.EXIT_ERROR);
    }
    final ICommonsList <File> aXmlFiles = CliHelper.collectXmlFiles (m_aXmlPaths);
    if (aXmlFiles.isEmpty ())
    {
      aErr.println ("[error] No XML documents found");
      aErr.flush ();
      return Integer.valueOf (SchotspotCli.EXIT_USAGE);
    }
    for (final File aFile : aXmlFiles)
      if (!aFile.isFile ())
      {
        aErr.println ("[error] The document '" + aFile + "' does not exist");
        aErr.flush ();
        return Integer.valueOf (SchotspotCli.EXIT_ERROR);
      }
    if (m_bNoBenchmark && m_bNoProfile)
    {
      aErr.println ("[error] --no-benchmark and --no-profile leave nothing to do");
      aErr.flush ();
      return Integer.valueOf (SchotspotCli.EXIT_USAGE);
    }

    final HotspotSettings aSettings;
    try
    {
      aSettings = _createSettings ();
    }
    catch (final IllegalArgumentException ex)
    {
      aErr.println ("[error] " + ex.getMessage ());
      aErr.flush ();
      return Integer.valueOf (SchotspotCli.EXIT_USAGE);
    }

    aOut.println ("Schematron: " + m_aSchematron);
    aOut.println ("Documents:  " + aXmlFiles.size ());
    aOut.flush ();
    final IHotspotProgressListener aListener = new IHotspotProgressListener ()
    {
      @Override
      public void onPhase (@NonNull final String sMessage)
      {
        aOut.println (sMessage);
        aOut.flush ();
      }

      @Override
      public void onForkStart (@NonNull final ForkRequest aRequest, final int nForkNumber, final int nForkCount)
      {
        aOut.print ("  [" + nForkNumber + "/" + nForkCount + "] " + aRequest.target ().getID () + " fork " + (aRequest.forkIndex () + 1) + " ... ");
        aOut.flush ();
      }

      @Override
      public void onForkEnd (@NonNull final ForkResult aResult)
      {
        if (aResult.isSuccess ())
        {
          final SampleStatistics aStats = new TargetBenchmarkResult (aResult.target (), new CommonsArrayList <> (aResult)).getPassStatistics ();
          aOut.println (FormatHelper.getDuration (aStats.median ()) +
                        " per pass" +
                        (aResult.warmupSteady () ? "" : " (warm-up not steady)"));
        }
        else
          aOut.println ("failed: " + aResult.errorMessage ());
        aOut.flush ();
      }
    };

    final HotspotRunResult aResult = new HotspotRunner ().run (m_aSchematron, aXmlFiles, aSettings, aListener);

    final String sName = StringHelper.isNotEmpty (m_sName) ? m_sName
                                                           : FilenameHelper.getBaseName (m_aSchematron.getName ()) +
                                                             "-" +
                                                             LocalDateTime.now ().format (TIMESTAMP);
    final File aJsonFile = new File (m_aOutDir, sName + ".json");
    final File aMarkdownFile = new File (m_aOutDir, sName + ".md");
    CliHelper.writeText (aJsonFile, HotspotResultJson.getAsString (aResult));
    CliHelper.writeText (aMarkdownFile, HotspotMarkdownWriter.getAsMarkdown (aResult));

    for (final String sWarning : new ResultAnalyzer ().getAllWarnings (aResult))
      aOut.println ("[warning] " + sWarning);
    aOut.println ("Result: " + aJsonFile);
    aOut.println ("Report: " + aMarkdownFile);
    aOut.flush ();
    return Integer.valueOf (SchotspotCli.EXIT_OK);
  }
}
