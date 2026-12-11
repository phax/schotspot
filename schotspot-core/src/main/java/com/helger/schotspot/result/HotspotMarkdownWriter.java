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
package com.helger.schotspot.result;

import static com.helger.schotspot.result.MarkdownHelper.getCode;
import static com.helger.schotspot.result.MarkdownHelper.getTableCode;
import static com.helger.schotspot.result.MarkdownHelper.getTableText;
import static com.helger.schotspot.result.MarkdownHelper.getText;

import java.util.Comparator;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.schotspot.bench.BenchmarkResult;
import com.helger.schotspot.bench.SampleStatistics;
import com.helger.schotspot.bench.TargetBenchmarkResult;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.profile.ExpressionProfile;
import com.helger.schotspot.profile.ProfileResult;
import com.helger.schotspot.run.DocumentInfo;
import com.helger.schotspot.run.EnvironmentInfo;
import com.helger.schotspot.run.FidelityResult;
import com.helger.schotspot.run.FidelityResult.DocumentFidelity;
import com.helger.schotspot.run.HotspotRunResult;
import com.helger.schotspot.run.RunSettingsInfo;

/**
 * Writes a {@link HotspotRunResult} as human readable Markdown report: the engine comparison with
 * a recommendation, the cost per document, the output consistency and the hotspots per dispatch
 * style.
 *
 * @author Philip Helger
 */
@Immutable
public final class HotspotMarkdownWriter
{
  /** Number of expressions in the hotspot tables */
  public static final int TOP_EXPRESSIONS = 20;
  /** Number of rules in the rule tables */
  public static final int TOP_RULES = 10;
  /** Maximum length of an expression in a table */
  public static final int MAX_EXPRESSION_LENGTH = 120;

  /** A rule, for the sums per rule */
  private record RuleKey (@NonNull String patternID, @NonNull String ruleID)
  {}

  private HotspotMarkdownWriter ()
  {}

  @NonNull
  private static String _getCi (@NonNull final SampleStatistics aStats)
  {
    return "+/- " + FormatHelper.getPercent (aStats.getRelativeCiHalfWidth ());
  }

  private static void _appendHeader (@NonNull final HotspotRunResult aResult, @NonNull final StringBuilder aSB)
  {
    aSB.append ("# Schematron performance report\n\n");
    aSB.append ("- Schematron: ")
       .append (getCode (aResult.schematronPath ()))
       .append (" (query binding ")
       .append (getCode (aResult.queryBinding ()))
       .append (", SHA-256 ")
       .append (getCode (aResult.schematronSha256 ().substring (0, Math.min (12, aResult.schematronSha256 ().length ()))))
       .append (")\n");
    aSB.append ("- Started: ").append (getText (aResult.startedAt ())).append ('\n');
    aSB.append ("- Tool version: ").append (getText (aResult.toolVersion ())).append ("\n\n");

    aSB.append ("| Document | Size |\n|---|---:|\n");
    for (final DocumentInfo aDoc : aResult.documents ())
      aSB.append ("| ")
         .append (getTableCode (aDoc.name ()))
         .append (" | ")
         .append (getTableText (FormatHelper.getBytes (aDoc.sizeBytes ())))
         .append (" |\n");
    aSB.append ('\n');
  }

  private static void _appendEnvironment (@NonNull final HotspotRunResult aResult, @NonNull final StringBuilder aSB)
  {
    final EnvironmentInfo aEnv = aResult.environment ();
    final RunSettingsInfo aSet = aResult.settings ();
    aSB.append ("## Environment and settings\n\n");
    aSB.append ("- Java: ")
       .append (getText (aEnv.javaVersion () + " (" + aEnv.javaVendor () + ", " + aEnv.vmName () + ")"))
       .append ('\n');
    aSB.append ("- OS: ")
       .append (getText (aEnv.osName () + " " + aEnv.osVersion () + " " + aEnv.osArch ()))
       .append (", ")
       .append (aEnv.availableProcessors ())
       .append (" processors\n");
    if (aEnv.forkJvmArgs ().isNotEmpty ())
      aSB.append ("- Fork JVM arguments: ").append (getCode (String.join (" ", aEnv.forkJvmArgs ()))).append ('\n');
    final StringBuilder aVersions = new StringBuilder ();
    aEnv.libraryVersions ().forEach ( (k, v) -> {
      if (aVersions.length () > 0)
        aVersions.append (", ");
      aVersions.append (k).append (' ').append (v);
    });
    aSB.append ("- Libraries: ").append (getText (aVersions.toString ())).append ('\n');
    if (aSet.benchmarkEnabled ())
      aSB.append ("- Benchmark: ")
         .append (aSet.forks ())
         .append (" fork(s) per target")
         .append (aSet.forkJvm () ? "" : " (in one JVM)")
         .append (", ")
         .append (aSet.warmupIterations ())
         .append ("-")
         .append (aSet.maxWarmupIterations ())
         .append (" warm-up and ")
         .append (aSet.measurementIterations ())
         .append (" measured iterations of at least ")
         .append (aSet.iterationMillis ())
         .append (" ms")
         .append (aSet.quick () ? " (quick mode)" : "")
         .append ('\n');
    if (aSet.profileEnabled ())
      aSB.append ("- Profile: ")
         .append (aSet.profileWarmupMillis ())
         .append (" ms warm-up, ")
         .append (aSet.profileRounds ())
         .append (" measured round(s)\n");
    aSB.append ('\n');
  }

  private static void _appendWarnings (@NonNull final HotspotRunResult aResult, @NonNull final StringBuilder aSB)
  {
    if (aResult.warnings ().isEmpty ())
      return;
    aSB.append ("## Warnings\n\n");
    for (final String sWarning : aResult.warnings ())
      aSB.append ("- ").append (getText (sWarning)).append ('\n');
    aSB.append ('\n');
  }

  @Nullable
  private static String _getComparison (@Nullable final TargetBenchmarkResult a, @Nullable final TargetBenchmarkResult b)
  {
    if (a == null || b == null || !a.hasMeasurements () || !b.hasMeasurements ())
      return null;
    final SampleStatistics aStatsA = a.getPassStatistics ();
    final SampleStatistics aStatsB = b.getPassStatistics ();
    final boolean bAFaster = aStatsA.median () <= aStatsB.median ();
    final TargetBenchmarkResult aFast = bAFaster ? a : b;
    final TargetBenchmarkResult aSlow = bAFaster ? b : a;
    final double dFactor = aSlow.getPassStatistics ().median () / aFast.getPassStatistics ().median ();
    final StringBuilder ret = new StringBuilder ();
    ret.append (aFast.target ().getDisplayName ())
       .append (" is ")
       .append (FormatHelper.getFactor (dFactor))
       .append (" as fast as ")
       .append (aSlow.target ().getDisplayName ());
    if (aStatsA.isSignificantlyDifferent (aStatsB))
      ret.append (" (significant)");
    else
      ret.append (" (within the noise - no significant difference)");
    return ret.toString ();
  }

  private static void _appendBenchmark (@NonNull final HotspotRunResult aResult,
                                        @NonNull final BenchmarkResult aBenchmark,
                                        @NonNull final StringBuilder aSB)
  {
    aSB.append ("## End-to-end performance\n\n");
    aSB.append ("Time of one pass over all documents (parsing and validation, warm JVM). ")
       .append ("The confidence interval is the 99 % interval of the median; ")
       .append ("two targets differ significantly only if their intervals do not overlap. ")
       .append ("\"Cold\" is a new JVM: setup is the Schematron preparation, first pass the first validation of all documents.\n\n");
    final ICommonsList <TargetBenchmarkResult> aRanking = aBenchmark.getRanking ();
    if (aRanking.isEmpty ())
    {
      aSB.append ("No target could be measured.\n\n");
      return;
    }
    final double dFastest = aRanking.getFirstOrNull ().getPassStatistics ().median ();
    aSB.append ("| Rank | Target | Median per pass | 99 % CI | vs. fastest | Cold setup | Cold first pass | Allocated per pass | GC share | Forks spread |\n");
    aSB.append ("|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|\n");
    int nRank = 0;
    for (final TargetBenchmarkResult aTarget : aRanking)
    {
      nRank++;
      final SampleStatistics aStats = aTarget.getPassStatistics ();
      aSB.append ("| ")
         .append (nRank)
         .append (" | ")
         .append (getTableText (aTarget.target ().getDisplayName ()))
         .append (" (")
         .append (getTableCode (aTarget.target ().getID ()))
         .append (") | ")
         .append (getTableText (FormatHelper.getDuration (aStats.median ())))
         .append (" | ")
         .append (getTableText (_getCi (aStats)))
         .append (" | ")
         .append (getTableText (FormatHelper.getFactor (aStats.median () / dFastest)))
         .append (" | ")
         .append (getTableText (FormatHelper.getDuration (aTarget.getSetupStatistics ().median ())))
         .append (" | ")
         .append (getTableText (FormatHelper.getDuration (aTarget.getFirstPassStatistics ().median ())))
         .append (" | ")
         .append (getTableText (aTarget.getAllocationStatistics ().count () == 0 ? "n/a"
                                                                                  : FormatHelper.getBytes (aTarget.getAllocationStatistics ()
                                                                                                                  .median ())))
         .append (" | ")
         .append (getTableText (FormatHelper.getPercent (aTarget.getGcTimeShare ())))
         .append (" | ")
         .append (getTableText (aTarget.getForkMedians ().length < 2 ? "-" : FormatHelper.getPercent (aTarget.getForkSpread ())))
         .append (" |\n");
    }
    aSB.append ('\n');
    for (final TargetBenchmarkResult aTarget : aBenchmark.targets ())
      if (!aTarget.hasMeasurements ())
        aSB.append ("- ")
           .append (getText (aTarget.target ().getDisplayName ()))
           .append (": not measured - ")
           .append (getText (String.join ("; ", aTarget.getAllErrorMessages ())))
           .append ('\n');

    // Recommendation
    aSB.append ("### Engine choice\n\n");
    final TargetBenchmarkResult aBest = aRanking.getFirstOrNull ();
    aSB.append ("- Fastest for repeated validations in a running JVM: **")
       .append (getText (aBest.target ().getDisplayName ()))
       .append ("**");
    if (aRanking.size () > 1)
    {
      final TargetBenchmarkResult aSecond = aRanking.get (1);
      if (aBest.getPassStatistics ().isSignificantlyDifferent (aSecond.getPassStatistics ()))
        aSB.append (" (significantly faster than the next)");
      else
        aSB.append (" (not significantly faster than ")
           .append (getText (aSecond.target ().getDisplayName ()))
           .append (")");
    }
    aSB.append ('\n');
    final ICommonsList <TargetBenchmarkResult> aCold = aRanking.getClone ();
    aCold.sort (Comparator.comparingDouble (x -> x.getSetupStatistics ().median () + x.getFirstPassStatistics ().median ()));
    final TargetBenchmarkResult aBestCold = aCold.getFirstOrNull ();
    aSB.append ("- Fastest for a single validation in a new process (setup and first pass): **")
       .append (getText (aBestCold.target ().getDisplayName ()))
       .append ("** (")
       .append (getText (FormatHelper.getDuration (aBestCold.getSetupStatistics ().median () +
                                                   aBestCold.getFirstPassStatistics ().median ())))
       .append (")\n");
    for (final EDispatchStyle eStyle : EDispatchStyle.values ())
    {
      final String s = _getComparison (aBenchmark.getTargetResult (new BenchmarkTarget (eStyle,
                                                                                                                             EXsltProcessor.SAXON)),
                                       aBenchmark.getTargetResult (new BenchmarkTarget (eStyle,
                                                                                                                             EXsltProcessor.PHOXTROT)));
      if (s != null)
        aSB.append ("- ").append (getText (s)).append ('\n');
    }
    for (final EXsltProcessor eProcessor : EXsltProcessor.values ())
    {
      final String s = _getComparison (aBenchmark.getTargetResult (new BenchmarkTarget (EDispatchStyle.ISO,
                                                                                                                             eProcessor)),
                                       aBenchmark.getTargetResult (new BenchmarkTarget (EDispatchStyle.SCHXSLT2,
                                                                                                                             eProcessor)));
      if (s != null)
        aSB.append ("- ").append (getText (s)).append ('\n');
    }
    aSB.append ('\n');

    // Per document
    if (aResult.documents ().size () > 1)
    {
      aSB.append ("### Per document\n\nMedian time of one validation.\n\n| Document |");
      for (final TargetBenchmarkResult aTarget : aRanking)
        aSB.append (' ').append (getTableCode (aTarget.target ().getID ())).append (" |");
      aSB.append ("\n|---|");
      for (int i = 0; i < aRanking.size (); ++i)
        aSB.append ("---:|");
      aSB.append ('\n');
      for (int i = 0; i < aResult.documents ().size (); ++i)
      {
        aSB.append ("| ").append (getTableCode (aResult.documents ().get (i).name ())).append (" |");
        for (final TargetBenchmarkResult aTarget : aRanking)
          aSB.append (' ')
             .append (getTableText (FormatHelper.getDuration (aTarget.getDocumentStatistics (i).median ())))
             .append (" |");
        aSB.append ('\n');
      }
      aSB.append ('\n');
    }

    // Output
    aSB.append ("### Output consistency\n\n");
    final ICommonsList <String> aDiffs = aBenchmark.getAllOutputDifferences (aResult.getAllDocumentNames ());
    if (aDiffs.isEmpty ())
      aSB.append ("All targets report the same failed asserts and successful reports, and every target produced the same output in every validation.\n\n");
    else
    {
      for (final String sDiff : aDiffs)
        aSB.append ("- ").append (getText (sDiff)).append ('\n');
      aSB.append ('\n');
    }
  }

  private static void _appendFidelity (@Nullable final FidelityResult aFidelity, @NonNull final StringBuilder aSB)
  {
    if (aFidelity == null)
      return;
    if (aFidelity.isFaithful ())
    {
      aSB.append ("The profile reproduces the failed asserts and successful reports of ")
         .append (getCode (aFidelity.referenceTargetID ()))
         .append (" on every document, so its numbers describe the real validation.\n\n");
      return;
    }
    aSB.append ("**The profile does not reproduce the results of ")
       .append (aFidelity.referenceTargetID () != null ? getCode (aFidelity.referenceTargetID ()) : "the pipeline")
       .append ("; its numbers are not reliable.**");
    if (aFidelity.errorMessage () != null)
      aSB.append (' ').append (getText (aFidelity.errorMessage ()));
    aSB.append ("\n\n");
    for (final DocumentFidelity aDoc : aFidelity.documents ())
      if (!aDoc.equal ())
      {
        aSB.append ("- ").append (getCode (aDoc.document ())).append (": ");
        if (aDoc.missingInProfile ().isNotEmpty ())
          aSB.append ("missing in the profile ").append (getText (String.join (", ", aDoc.missingInProfile ()))).append ("; ");
        if (aDoc.extraInProfile ().isNotEmpty ())
          aSB.append ("only in the profile ").append (getText (String.join (", ", aDoc.extraInProfile ()))).append ("; ");
        if (aDoc.note () != null)
          aSB.append (getText (aDoc.note ()));
        aSB.append ('\n');
      }
    aSB.append ('\n');
  }

  private static void _appendProfile (@NonNull final HotspotRunResult aResult,
                                      @NonNull final ProfileResult aProfile,
                                      @NonNull final StringBuilder aSB)
  {
    aSB.append ("## Hotspots - ").append (getText (aProfile.style ().getDisplayName ())).append (" (profiled on phoxtrot)\n\n");
    _appendFidelity (aResult.getFidelity (aProfile.style ()), aSB);
    final long nTotalSteps = aProfile.getTotalSteps ();
    aSB.append ("Total: ")
       .append (FormatHelper.getCount (aProfile.getTotalEvaluations ()))
       .append (" evaluations, ")
       .append (FormatHelper.getCount (nTotalSteps))
       .append (" phoxtrot steps, ")
       .append (getText (FormatHelper.getDuration (aProfile.getTotalNanos ())))
       .append (" evaluation time over all documents. ")
       .append ("Steps are the deterministic measure of the work; times are the median of the measured rounds.\n\n");

    // Per rule
    final ICommonsOrderedMap <RuleKey, long []> aRules = new CommonsLinkedHashMap <> ();
    for (final ExpressionProfile aExpr : aProfile.expressions ())
    {
      final long [] aSum = aRules.computeIfAbsent (new RuleKey (aExpr.ref ().patternID (), aExpr.ref ().ruleID ()),
                                                   k -> new long [2]);
      aSum[0] += aExpr.steps ();
      aSum[1] += aExpr.nanos ();
    }
    final ICommonsList <RuleKey> aRuleKeys = new CommonsArrayList <> (aRules.keySet ());
    aRuleKeys.sort (Comparator.comparingLong ( (final RuleKey x) -> aRules.get (x)[0]).reversed ());
    aSB.append ("### Most expensive rules\n\n| # | Pattern | Rule | Steps | Share | Time |\n|---:|---|---|---:|---:|---:|\n");
    for (int i = 0; i < Math.min (TOP_RULES, aRuleKeys.size ()); ++i)
    {
      final RuleKey aKey = aRuleKeys.get (i);
      final long [] aSum = aRules.get (aKey);
      aSB.append ("| ")
         .append (i + 1)
         .append (" | ")
         .append (getTableCode (aKey.patternID ()))
         .append (" | ")
         .append (getTableCode (aKey.ruleID ()))
         .append (" | ")
         .append (getTableText (FormatHelper.getCount (aSum[0])))
         .append (" | ")
         .append (getTableText (FormatHelper.getPercent (nTotalSteps == 0 ? 0 : aSum[0] / (double) nTotalSteps)))
         .append (" | ")
         .append (getTableText (FormatHelper.getDuration (aSum[1])))
         .append (" |\n");
    }
    aSB.append ('\n');

    // Per expression
    aSB.append ("### Most expensive expressions\n\n");
    aSB.append ("| # | Location | Expression | Evaluations | Steps | Share | Time | Allocated |\n");
    aSB.append ("|---:|---|---|---:|---:|---:|---:|---:|\n");
    int nIndex = 0;
    for (final ExpressionProfile aExpr : aProfile.getTopBySteps (TOP_EXPRESSIONS))
    {
      nIndex++;
      aSB.append ("| ")
         .append (nIndex)
         .append (" | ")
         .append (getTableText (aExpr.ref ().getDisplayLocation ()))
         .append (" | ")
         .append (getTableCode (FormatHelper.getAbbreviated (aExpr.ref ().expression (), MAX_EXPRESSION_LENGTH)))
         .append (" | ")
         .append (getTableText (FormatHelper.getCount (aExpr.evaluations ())))
         .append (" | ")
         .append (getTableText (FormatHelper.getCount (aExpr.steps ())))
         .append (" | ")
         .append (getTableText (FormatHelper.getPercent (nTotalSteps == 0 ? 0 : aExpr.steps () / (double) nTotalSteps)))
         .append (" | ")
         .append (getTableText (FormatHelper.getDuration (aExpr.nanos ())))
         .append (" | ")
         .append (getTableText (FormatHelper.getBytes (aExpr.allocatedBytes ())))
         .append (" |\n");
    }
    aSB.append ('\n');

    final ICommonsList <ExpressionProfile> aErrors = aProfile.expressions ().getAll (x -> x.errorMessage () != null);
    if (aErrors.isNotEmpty ())
    {
      aSB.append ("Expressions with errors:\n\n");
      for (final ExpressionProfile aExpr : aErrors)
        aSB.append ("- ")
           .append (getText (aExpr.ref ().getDisplayLocation ()))
           .append (": ")
           .append (getText (aExpr.errorMessage ()))
           .append ('\n');
      aSB.append ('\n');
    }
  }

  /**
   * @param aResult
   *        The result. May not be <code>null</code>.
   * @return The Markdown report. Never <code>null</code>.
   */
  @NonNull
  public static String getAsMarkdown (@NonNull final HotspotRunResult aResult)
  {
    ValueEnforcer.notNull (aResult, "Result");
    final StringBuilder aSB = new StringBuilder ();
    _appendHeader (aResult, aSB);
    _appendWarnings (aResult, aSB);
    if (aResult.benchmark () != null)
      _appendBenchmark (aResult, aResult.benchmark (), aSB);
    for (final ProfileResult aProfile : aResult.profiles ())
      _appendProfile (aResult, aProfile, aSB);
    if (aResult.profilerLimitations ().isNotEmpty ())
    {
      aSB.append ("## Profiler limitations for this Schematron\n\n");
      for (final String s : aResult.profilerLimitations ())
        aSB.append ("- ").append (getText (s)).append ('\n');
      aSB.append ('\n');
    }
    _appendEnvironment (aResult, aSB);
    return aSB.toString ();
  }
}
