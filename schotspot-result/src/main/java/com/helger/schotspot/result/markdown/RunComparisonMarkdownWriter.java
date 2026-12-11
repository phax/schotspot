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
package com.helger.schotspot.result.markdown;

import static com.helger.schotspot.result.markdown.MarkdownHelper.getTableCode;
import static com.helger.schotspot.result.markdown.MarkdownHelper.getTableText;
import static com.helger.schotspot.result.markdown.MarkdownHelper.getText;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.schotspot.result.compare.EChangeVerdict;
import com.helger.schotspot.result.compare.RunComparison;
import com.helger.schotspot.result.compare.RunComparison.ExpressionDelta;
import com.helger.schotspot.result.compare.RunComparison.ProfileDelta;
import com.helger.schotspot.result.compare.RunComparison.TargetDelta;
import com.helger.schotspot.result.stats.SampleStatistics;
import com.helger.schotspot.result.util.FormatHelper;

/**
 * Writes a {@link RunComparison} as Markdown.
 *
 * @author Philip Helger
 */
@Immutable
public final class RunComparisonMarkdownWriter
{
  private RunComparisonMarkdownWriter ()
  {}

  @NonNull
  private static String _getMedian (@Nullable final SampleStatistics aStats)
  {
    return aStats == null ? "-" : FormatHelper.getDuration (aStats.median ());
  }

  @NonNull
  private static String _getSteps (final long nSteps)
  {
    return nSteps < 0 ? "-" : FormatHelper.getCount (nSteps);
  }

  /**
   * @param aComparison
   *        The comparison. May not be <code>null</code>.
   * @return The Markdown report. Never <code>null</code>.
   */
  @NonNull
  public static String getAsMarkdown (@NonNull final RunComparison aComparison)
  {
    ValueEnforcer.notNull (aComparison, "Comparison");
    final StringBuilder aSB = new StringBuilder ();
    aSB.append ("# Schematron performance comparison\n\n");
    aSB.append ("- Baseline: ").append (getText (aComparison.baselineStartedAt ())).append ('\n');
    aSB.append ("- Current: ").append (getText (aComparison.currentStartedAt ())).append ("\n\n");

    if (aComparison.comparabilityNotes ().isNotEmpty ())
    {
      aSB.append ("## Differences between the runs\n\n");
      for (final String s : aComparison.comparabilityNotes ())
        aSB.append ("- ").append (getText (s)).append ('\n');
      aSB.append ('\n');
    }

    aSB.append ("## End-to-end performance\n\n");
    aSB.append ("Median time of one pass over all documents. A change is significant only if the 99 % confidence intervals do not overlap.\n\n");
    aSB.append ("| Target | Baseline | Current | Change | Verdict |\n|---|---:|---:|---:|---|\n");
    for (final TargetDelta aDelta : aComparison.targets ())
      aSB.append ("| ")
         .append (getTableCode (aDelta.targetID ()))
         .append (" | ")
         .append (getTableText (_getMedian (aDelta.baseline ())))
         .append (" | ")
         .append (getTableText (_getMedian (aDelta.current ())))
         .append (" | ")
         .append (getTableText (aDelta.verdict () == EChangeVerdict.NOT_COMPARABLE ? "-"
                                                                                    : FormatHelper.getSignedPercent (aDelta.getRelativeChange ())))
         .append (" | ")
         .append (getTableText (aDelta.verdict ().getID ()))
         .append (" |\n");
    aSB.append ('\n');

    aSB.append ("## Results\n\n");
    if (aComparison.outputChanges ().isEmpty ())
      aSB.append ("No document changed its failed asserts or successful reports.\n\n");
    else
    {
      for (final String s : aComparison.outputChanges ())
        aSB.append ("- ").append (getText (s)).append ('\n');
      aSB.append ('\n');
    }

    for (final ProfileDelta aProfile : aComparison.profiles ())
    {
      aSB.append ("## Profile - ").append (getText (aProfile.style ().displayName ())).append ("\n\n");
      aSB.append ("Total phoxtrot steps: ")
         .append (FormatHelper.getCount (aProfile.baselineTotalSteps ()))
         .append (" -> ")
         .append (FormatHelper.getCount (aProfile.currentTotalSteps ()));
      if (aProfile.baselineTotalSteps () > 0)
        aSB.append (" (")
           .append (FormatHelper.getSignedPercent (aProfile.currentTotalSteps () / (double) aProfile.baselineTotalSteps () - 1))
           .append (")");
      aSB.append ("\n\n");
      if (aProfile.changedExpressions ().isEmpty ())
      {
        aSB.append ("No expression changed its steps.\n\n");
        continue;
      }
      aSB.append ("| Location | Expression | Baseline steps | Current steps | Change |\n|---|---|---:|---:|---:|\n");
      for (final ExpressionDelta aDelta : aProfile.changedExpressions ())
        aSB.append ("| ")
           .append (getTableText (aDelta.location ()))
           .append (" | ")
           .append (getTableCode (FormatHelper.getAbbreviated (aDelta.expression (),
                                                               HotspotMarkdownWriter.MAX_EXPRESSION_LENGTH)))
           .append (" | ")
           .append (getTableText (_getSteps (aDelta.baselineSteps ())))
           .append (" | ")
           .append (getTableText (_getSteps (aDelta.currentSteps ())))
           .append (" | ")
           .append (getTableText ((aDelta.getStepDelta () > 0 ? "+" : "") + FormatHelper.getCount (aDelta.getStepDelta ())))
           .append (" |\n");
      aSB.append ('\n');
    }
    return aSB.toString ();
  }
}
