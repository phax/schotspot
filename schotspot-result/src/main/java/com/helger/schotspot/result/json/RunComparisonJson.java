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
package com.helger.schotspot.result.json;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.json.IJsonArray;
import com.helger.json.IJsonObject;
import com.helger.json.JsonArray;
import com.helger.json.JsonObject;
import com.helger.schotspot.result.CSchotspotResult;
import com.helger.schotspot.result.compare.RunComparison;
import com.helger.schotspot.result.compare.RunComparison.ExpressionDelta;
import com.helger.schotspot.result.compare.RunComparison.ProfileDelta;
import com.helger.schotspot.result.compare.RunComparison.TargetDelta;
import com.helger.schotspot.result.stats.SampleStatistics;

/**
 * Writes a {@link RunComparison} as JSON, e.g. for CI pipelines.
 *
 * @author Philip Helger
 */
@Immutable
public final class RunComparisonJson
{
  private RunComparisonJson ()
  {}

  @Nullable
  private static IJsonObject _getStats (@Nullable final SampleStatistics aStats)
  {
    if (aStats == null)
      return null;
    return new JsonObject ().add (CSchotspotResult.MEDIAN, aStats.median ()).add (CSchotspotResult.CI_LOW, aStats.ciLow ()).add (CSchotspotResult.CI_HIGH, aStats.ciHigh ());
  }

  /**
   * @param aComparison
   *        The comparison. May not be <code>null</code>.
   * @return The JSON form. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final RunComparison aComparison)
  {
    ValueEnforcer.notNull (aComparison, "Comparison");
    final IJsonArray aTargets = new JsonArray ();
    for (final TargetDelta aDelta : aComparison.targets ())
      aTargets.add (new JsonObject ().add (CSchotspotResult.TARGET, aDelta.targetID ())
                                     .addIfNotNull (CSchotspotResult.BASELINE_PASS_NANOS, _getStats (aDelta.baseline ()))
                                     .addIfNotNull (CSchotspotResult.CURRENT_PASS_NANOS, _getStats (aDelta.current ()))
                                     .add (CSchotspotResult.RELATIVE_CHANGE, aDelta.getRelativeChange ())
                                     .add (CSchotspotResult.VERDICT, aDelta.verdict ().getID ()));
    final IJsonArray aProfiles = new JsonArray ();
    for (final ProfileDelta aProfile : aComparison.profiles ())
    {
      final IJsonArray aExpressions = new JsonArray ();
      for (final ExpressionDelta aDelta : aProfile.changedExpressions ())
        aExpressions.add (new JsonObject ().add (CSchotspotResult.KEY, aDelta.key ())
                                           .add (CSchotspotResult.EXPRESSION, aDelta.expression ())
                                           .add (CSchotspotResult.BASELINE_STEPS, aDelta.baselineSteps ())
                                           .add (CSchotspotResult.CURRENT_STEPS, aDelta.currentSteps ()));
      aProfiles.add (new JsonObject ().add (CSchotspotResult.STYLE, aProfile.style ().id ())
                                      .add (CSchotspotResult.BASELINE_TOTAL_STEPS, aProfile.baselineTotalSteps ())
                                      .add (CSchotspotResult.CURRENT_TOTAL_STEPS, aProfile.currentTotalSteps ())
                                      .add (CSchotspotResult.CHANGED_EXPRESSIONS, aExpressions));
    }
    return new JsonObject ().add (CSchotspotResult.BASELINE_STARTED_AT, aComparison.baselineStartedAt ())
                            .add (CSchotspotResult.CURRENT_STARTED_AT, aComparison.currentStartedAt ())
                            .add (CSchotspotResult.REGRESSION, aComparison.hasRegression ())
                            .add (CSchotspotResult.COMPARABILITY_NOTES, new JsonArray ().addAll (aComparison.comparabilityNotes ()))
                            .add (CSchotspotResult.TARGETS, aTargets)
                            .add (CSchotspotResult.OUTPUT_CHANGES, new JsonArray ().addAll (aComparison.outputChanges ()))
                            .add (CSchotspotResult.PROFILES, aProfiles);
  }
}
