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

import java.util.Comparator;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.CommonsLinkedHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.collection.commons.ICommonsOrderedSet;
import com.helger.schotspot.result.compare.RunComparison.ExpressionDelta;
import com.helger.schotspot.result.compare.RunComparison.ProfileDelta;
import com.helger.schotspot.result.compare.RunComparison.TargetDelta;
import com.helger.schotspot.result.model.DocumentInfo;
import com.helger.schotspot.result.model.EnvironmentInfo;
import com.helger.schotspot.result.model.ExpressionProfile;
import com.helger.schotspot.result.model.HotspotRunResult;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.result.model.ResultTarget;
import com.helger.schotspot.result.model.RunSettingsInfo;
import com.helger.schotspot.result.model.SvrlSummary;
import com.helger.schotspot.result.model.TargetBenchmarkResult;
import com.helger.schotspot.result.stats.SampleStatistics;

/**
 * Compares a run with a baseline run: the end-to-end time per target (significant only if the
 * confidence intervals do not overlap), the results per document, and the phoxtrot steps per
 * expression. Expressions are matched by their key (pattern, rule, kind, position in the rule).
 *
 * @author Philip Helger
 */
@Immutable
public final class RunComparator
{
  /** The number of changed expressions reported per style */
  public static final int TOP_CHANGED_EXPRESSIONS = 20;

  private RunComparator ()
  {}

  private static void _addNoteIfDifferent (@NonNull final ICommonsList <String> aNotes,
                                           @NonNull final String sWhat,
                                           @NonNull final Object aBaseline,
                                           @NonNull final Object aCurrent)
  {
    if (!aBaseline.equals (aCurrent))
      aNotes.add (sWhat + " differs: " + aBaseline + " (baseline) vs. " + aCurrent + " (current)");
  }

  @NonNull
  private static ICommonsList <String> _getComparabilityNotes (@NonNull final HotspotRunResult aBaseline,
                                                               @NonNull final HotspotRunResult aCurrent)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    if (!aBaseline.schematronSha256 ().equals (aCurrent.schematronSha256 ()))
      ret.add ("The Schematron content differs");
    _addNoteIfDifferent (ret,
                         "The documents (by content)",
                         aBaseline.documents ().getAllMapped (DocumentInfo::sha256),
                         aCurrent.documents ().getAllMapped (DocumentInfo::sha256));
    final EnvironmentInfo aEnvA = aBaseline.environment ();
    final EnvironmentInfo aEnvB = aCurrent.environment ();
    _addNoteIfDifferent (ret, "The Java version", aEnvA.javaVersion (), aEnvB.javaVersion ());
    _addNoteIfDifferent (ret, "The JVM", aEnvA.vmName (), aEnvB.vmName ());
    _addNoteIfDifferent (ret, "The OS", aEnvA.osName () + " " + aEnvA.osArch (), aEnvB.osName () + " " + aEnvB.osArch ());
    _addNoteIfDifferent (ret,
                         "The number of processors",
                         Integer.valueOf (aEnvA.availableProcessors ()),
                         Integer.valueOf (aEnvB.availableProcessors ()));
    _addNoteIfDifferent (ret, "The fork JVM arguments", aEnvA.forkJvmArgs (), aEnvB.forkJvmArgs ());
    _addNoteIfDifferent (ret, "The library versions", aEnvA.libraryVersions (), aEnvB.libraryVersions ());
    final RunSettingsInfo aSetA = aBaseline.settings ();
    final RunSettingsInfo aSetB = aCurrent.settings ();
    _addNoteIfDifferent (ret, "Quick mode", Boolean.valueOf (aSetA.quick ()), Boolean.valueOf (aSetB.quick ()));
    _addNoteIfDifferent (ret, "Forks", Integer.valueOf (aSetA.forks ()), Integer.valueOf (aSetB.forks ()));
    _addNoteIfDifferent (ret,
                         "Measured iterations",
                         Integer.valueOf (aSetA.measurementIterations ()),
                         Integer.valueOf (aSetB.measurementIterations ()));
    _addNoteIfDifferent (ret,
                         "Iteration duration (ms)",
                         Long.valueOf (aSetA.iterationMillis ()),
                         Long.valueOf (aSetB.iterationMillis ()));
    _addNoteIfDifferent (ret, "Forked JVMs", Boolean.valueOf (aSetA.forkJvm ()), Boolean.valueOf (aSetB.forkJvm ()));
    return ret;
  }

  @NonNull
  private static ICommonsList <TargetDelta> _getTargetDeltas (@NonNull final HotspotRunResult aBaseline,
                                                              @NonNull final HotspotRunResult aCurrent)
  {
    final ICommonsOrderedSet <ResultTarget> aTargets = new CommonsLinkedHashSet <> ();
    if (aBaseline.benchmark () != null)
      aBaseline.benchmark ().targets ().forEach (x -> aTargets.add (x.target ()));
    if (aCurrent.benchmark () != null)
      aCurrent.benchmark ().targets ().forEach (x -> aTargets.add (x.target ()));

    final ICommonsList <TargetDelta> ret = new CommonsArrayList <> ();
    for (final ResultTarget aTarget : aTargets)
    {
      final TargetBenchmarkResult aA = aBaseline.benchmark () == null ? null : aBaseline.benchmark ().getTargetResult (aTarget);
      final TargetBenchmarkResult aB = aCurrent.benchmark () == null ? null : aCurrent.benchmark ().getTargetResult (aTarget);
      final SampleStatistics aStatsA = aA != null && aA.hasMeasurements () ? aA.getPassStatistics () : null;
      final SampleStatistics aStatsB = aB != null && aB.hasMeasurements () ? aB.getPassStatistics () : null;
      final EChangeVerdict eVerdict;
      if (aStatsA == null || aStatsB == null)
        eVerdict = EChangeVerdict.NOT_COMPARABLE;
      else
        if (!aStatsA.isSignificantlyDifferent (aStatsB))
          eVerdict = EChangeVerdict.NO_SIGNIFICANT_CHANGE;
        else
          eVerdict = aStatsB.median () < aStatsA.median () ? EChangeVerdict.FASTER : EChangeVerdict.SLOWER;
      ret.add (new TargetDelta (aTarget.getID (), aStatsA, aStatsB, eVerdict));
    }
    return ret;
  }

  @NonNull
  private static ICommonsList <String> _getOutputChanges (@NonNull final HotspotRunResult aBaseline,
                                                          @NonNull final HotspotRunResult aCurrent)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    if (aBaseline.benchmark () == null || aCurrent.benchmark () == null)
      return ret;
    for (final TargetBenchmarkResult aB : aCurrent.benchmark ().targets ())
    {
      final TargetBenchmarkResult aA = aBaseline.benchmark ().getTargetResult (aB.target ());
      if (aA == null)
        continue;
      final ICommonsList <SvrlSummary> aOutA = aA.getDocumentOutputs ();
      final ICommonsList <SvrlSummary> aOutB = aB.getDocumentOutputs ();
      if (aOutA == null || aOutB == null)
        continue;
      // Match the documents by content
      for (int j = 0; j < Math.min (aOutB.size (), aCurrent.documents ().size ()); ++j)
      {
        final DocumentInfo aDocB = aCurrent.documents ().get (j);
        for (int i = 0; i < Math.min (aOutA.size (), aBaseline.documents ().size ()); ++i)
          if (aBaseline.documents ().get (i).sha256 ().equals (aDocB.sha256 ()))
          {
            final SvrlSummary aSumA = aOutA.get (i);
            final SvrlSummary aSumB = aOutB.get (j);
            if (aSumA.isSuccess () != aSumB.isSuccess () || !aSumA.resultIDs ().equals (aSumB.resultIDs ()))
              ret.add ("[" +
                       aB.target ().getID () +
                       "] " +
                       aDocB.name () +
                       ": " +
                       (aSumA.isSuccess () ? aSumA.resultIDs ().size () + " results" : "error") +
                       " before, " +
                       (aSumB.isSuccess () ? aSumB.resultIDs ().size () + " results" : "error") +
                       " now");
            break;
          }
      }
    }
    return ret;
  }

  @NonNull
  private static ProfileDelta _getProfileDelta (@NonNull final ProfileResult aA, @NonNull final ProfileResult aB)
  {
    final ICommonsOrderedMap <String, ExpressionProfile> aMapA = new CommonsLinkedHashMap <> ();
    aA.expressions ().forEach (x -> aMapA.put (x.ref ().getKey (), x));
    final ICommonsOrderedMap <String, ExpressionProfile> aMapB = new CommonsLinkedHashMap <> ();
    aB.expressions ().forEach (x -> aMapB.put (x.ref ().getKey (), x));
    final ICommonsOrderedSet <String> aKeys = new CommonsLinkedHashSet <> (aMapA.keySet ());
    aKeys.addAll (aMapB.keySet ());

    final ICommonsList <ExpressionDelta> aDeltas = new CommonsArrayList <> ();
    for (final String sKey : aKeys)
    {
      final ExpressionProfile aExprA = aMapA.get (sKey);
      final ExpressionProfile aExprB = aMapB.get (sKey);
      final ExpressionProfile aAny = aExprB != null ? aExprB : aExprA;
      final ExpressionDelta aDelta = new ExpressionDelta (sKey,
                                                          aAny.ref ().getDisplayLocation (),
                                                          aAny.ref ().expression (),
                                                          aExprA == null ? -1 : aExprA.steps (),
                                                          aExprB == null ? -1 : aExprB.steps ());
      if (aDelta.getStepDelta () != 0 || aExprA == null || aExprB == null)
        aDeltas.add (aDelta);
    }
    aDeltas.sort (Comparator.comparingLong ( (final ExpressionDelta x) -> Math.abs (x.getStepDelta ())).reversed ());
    return new ProfileDelta (aB.style (),
                             aA.getTotalSteps (),
                             aB.getTotalSteps (),
                             new CommonsArrayList <> (aDeltas.subList (0, Math.min (TOP_CHANGED_EXPRESSIONS, aDeltas.size ()))));
  }

  /**
   * Compare a run with a baseline.
   *
   * @param aBaseline
   *        The baseline run. May not be <code>null</code>.
   * @param aCurrent
   *        The current run. May not be <code>null</code>.
   * @return The comparison. Never <code>null</code>.
   */
  @NonNull
  public static RunComparison compare (@NonNull final HotspotRunResult aBaseline, @NonNull final HotspotRunResult aCurrent)
  {
    ValueEnforcer.notNull (aBaseline, "Baseline");
    ValueEnforcer.notNull (aCurrent, "Current");

    final ICommonsList <ProfileDelta> aProfiles = new CommonsArrayList <> ();
    for (final ProfileResult aB : aCurrent.profiles ())
    {
      final ProfileResult aA = aBaseline.getProfile (aB.style ().id ());
      if (aA != null)
        aProfiles.add (_getProfileDelta (aA, aB));
    }
    return new RunComparison (aBaseline.startedAt (),
                              aCurrent.startedAt (),
                              _getComparabilityNotes (aBaseline, aCurrent),
                              _getTargetDeltas (aBaseline, aCurrent),
                              _getOutputChanges (aBaseline, aCurrent),
                              aProfiles);
  }
}
