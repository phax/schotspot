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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.result.model.ResultStyle;
import com.helger.schotspot.result.stats.SampleStatistics;

/**
 * The comparison of a run with a baseline run.
 *
 * @param baselineStartedAt
 *        Start of the baseline run. Never <code>null</code>.
 * @param currentStartedAt
 *        Start of the current run. Never <code>null</code>.
 * @param comparabilityNotes
 *        Differences between the runs other than the measurements (Schematron, documents,
 *        environment, settings). Never <code>null</code>.
 * @param targets
 *        The change per target. Never <code>null</code>.
 * @param outputChanges
 *        Documents whose results changed. Never <code>null</code>.
 * @param profiles
 *        The change of the profile per dispatch style. Never <code>null</code>.
 * @author Philip Helger
 */
public record RunComparison (@NonNull String baselineStartedAt,
                             @NonNull String currentStartedAt,
                             @NonNull ICommonsList <String> comparabilityNotes,
                             @NonNull ICommonsList <TargetDelta> targets,
                             @NonNull ICommonsList <String> outputChanges,
                             @NonNull ICommonsList <ProfileDelta> profiles)
{
  /**
   * The change of one target.
   *
   * @param targetID
   *        The target. Never <code>null</code>.
   * @param baseline
   *        The pass statistics of the baseline. <code>null</code> if not measured there.
   * @param current
   *        The pass statistics of the current run. <code>null</code> if not measured there.
   * @param verdict
   *        The verdict. Never <code>null</code>.
   */
  public record TargetDelta (@NonNull String targetID,
                             @Nullable SampleStatistics baseline,
                             @Nullable SampleStatistics current,
                             @NonNull EChangeVerdict verdict)
  {
    public TargetDelta
    {
      ValueEnforcer.notNull (targetID, "TargetID");
      ValueEnforcer.notNull (verdict, "Verdict");
    }

    /**
     * @return The relative change of the median, e.g. <code>-0.1</code> for 10 % faster.
     *         <code>0</code> if not comparable.
     */
    public double getRelativeChange ()
    {
      if (baseline == null || current == null || baseline.median () == 0)
        return 0;
      return current.median () / baseline.median () - 1;
    }
  }

  /**
   * The change of the steps of one expression.
   *
   * @param key
   *        The expression key. Never <code>null</code>.
   * @param location
   *        The display location. Never <code>null</code>.
   * @param expression
   *        The expression of the current run (or the baseline if removed). Never <code>null</code>.
   * @param baselineSteps
   *        Steps in the baseline, <code>-1</code> if the expression is new.
   * @param currentSteps
   *        Steps in the current run, <code>-1</code> if the expression was removed.
   */
  public record ExpressionDelta (@NonNull String key,
                                 @NonNull String location,
                                 @NonNull String expression,
                                 long baselineSteps,
                                 long currentSteps)
  {
    public ExpressionDelta
    {
      ValueEnforcer.notNull (key, "Key");
      ValueEnforcer.notNull (location, "Location");
      ValueEnforcer.notNull (expression, "Expression");
    }

    /**
     * @return The absolute change of the steps (a missing side counts as 0).
     */
    public long getStepDelta ()
    {
      return Math.max (0, currentSteps) - Math.max (0, baselineSteps);
    }
  }

  /**
   * The change of the profile of one dispatch style.
   *
   * @param style
   *        The style. Never <code>null</code>.
   * @param baselineTotalSteps
   *        Total steps of the baseline.
   * @param currentTotalSteps
   *        Total steps of the current run.
   * @param changedExpressions
   *        The expressions with the largest change of steps, largest first. Never
   *        <code>null</code>.
   */
  public record ProfileDelta (@NonNull ResultStyle style,
                              long baselineTotalSteps,
                              long currentTotalSteps,
                              @NonNull ICommonsList <ExpressionDelta> changedExpressions)
  {
    public ProfileDelta
    {
      ValueEnforcer.notNull (style, "Style");
      ValueEnforcer.notNull (changedExpressions, "ChangedExpressions");
      changedExpressions = new CommonsArrayList <> (changedExpressions);
    }
  }

  public RunComparison
  {
    ValueEnforcer.notNull (baselineStartedAt, "BaselineStartedAt");
    ValueEnforcer.notNull (currentStartedAt, "CurrentStartedAt");
    ValueEnforcer.notNull (comparabilityNotes, "ComparabilityNotes");
    ValueEnforcer.notNull (targets, "Targets");
    ValueEnforcer.notNull (outputChanges, "OutputChanges");
    ValueEnforcer.notNull (profiles, "Profiles");
    comparabilityNotes = new CommonsArrayList <> (comparabilityNotes);
    targets = new CommonsArrayList <> (targets);
    outputChanges = new CommonsArrayList <> (outputChanges);
    profiles = new CommonsArrayList <> (profiles);
  }

  /**
   * @return <code>true</code> if at least one target is significantly slower.
   */
  public boolean hasRegression ()
  {
    return targets.containsAny (x -> x.verdict () == EChangeVerdict.SLOWER);
  }
}
