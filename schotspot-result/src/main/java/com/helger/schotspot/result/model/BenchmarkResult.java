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
package com.helger.schotspot.result.model;

import java.util.Comparator;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;

/**
 * The end-to-end benchmark of all targets.
 *
 * @param targets
 *        The result per target, in the order of the requested targets. Never <code>null</code>.
 * @author Philip Helger
 */
public record BenchmarkResult (@NonNull ICommonsList <TargetBenchmarkResult> targets)
{
  public BenchmarkResult
  {
    ValueEnforcer.notNull (targets, "Targets");
    targets = new CommonsArrayList <> (targets);
  }

  /**
   * @param aTarget
   *        The target. May be <code>null</code>.
   * @return The result of the target or <code>null</code>.
   */
  @Nullable
  public TargetBenchmarkResult getTargetResult (@Nullable final ResultTarget aTarget)
  {
    return targets.findFirst (x -> x.target ().equals (aTarget));
  }

  /**
   * @param sTargetID
   *        The target ID, e.g. <code>iso:saxon</code>. May be <code>null</code>.
   * @return The result of the target or <code>null</code>.
   */
  @Nullable
  public TargetBenchmarkResult getTargetResult (@Nullable final String sTargetID)
  {
    return targets.findFirst (x -> x.target ().getID ().equals (sTargetID));
  }

  /**
   * @return The targets with measurements, fastest first (by median pass time). Never
   *         <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <TargetBenchmarkResult> getRanking ()
  {
    final ICommonsList <TargetBenchmarkResult> ret = targets.getAll (TargetBenchmarkResult::hasMeasurements);
    ret.sort (Comparator.comparingDouble (x -> x.getPassStatistics ().median ()));
    return ret;
  }

  /**
   * Compare the outputs of all targets. The result IDs (failed asserts and successful reports) must
   * be equal for all targets; the complete canonical output must be equal for the targets of the
   * same dispatch style (the styles write different SVRL details).
   *
   * @param aDocumentNames
   *        The names of the documents, for the messages. May not be <code>null</code>.
   * @return A message per difference. Empty if all targets agree. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllOutputDifferences (@NonNull final ICommonsList <String> aDocumentNames)
  {
    ValueEnforcer.notNull (aDocumentNames, "DocumentNames");
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    TargetBenchmarkResult aReference = null;
    ICommonsList <SvrlSummary> aReferenceOutputs = null;
    for (final TargetBenchmarkResult aTarget : targets)
    {
      final ICommonsList <SvrlSummary> aOutputs = aTarget.getDocumentOutputs ();
      if (aOutputs == null)
        continue;
      if (!aTarget.isOutputStable ())
        ret.add ("[" + aTarget.target ().getID () + "] the output changed between validations or forks");
      if (aReference == null)
      {
        aReference = aTarget;
        aReferenceOutputs = aOutputs;
        continue;
      }
      for (int i = 0; i < Math.min (aOutputs.size (), aReferenceOutputs.size ()); ++i)
      {
        final SvrlSummary aRef = aReferenceOutputs.get (i);
        final SvrlSummary aCur = aOutputs.get (i);
        final String sDoc = i < aDocumentNames.size () ? aDocumentNames.get (i) : "#" + (i + 1);
        if (aRef.isSuccess () != aCur.isSuccess ())
          ret.add ("[" +
                   sDoc +
                   "] " +
                   aReference.target ().getID () +
                   (aRef.isSuccess () ? " validated" : " failed") +
                   ", " +
                   aTarget.target ().getID () +
                   (aCur.isSuccess () ? " validated" : " failed"));
        else
          if (!aRef.resultIDs ().equals (aCur.resultIDs ()))
            ret.add ("[" +
                     sDoc +
                     "] " +
                     aReference.target ().getID () +
                     " reports " +
                     aRef.resultIDs ().size () +
                     " results, " +
                     aTarget.target ().getID () +
                     " " +
                     aCur.resultIDs ().size () +
                     " (or other IDs)");
      }
    }

    for (int i = 0; i < targets.size (); ++i)
      for (int j = i + 1; j < targets.size (); ++j)
      {
        final TargetBenchmarkResult a = targets.get (i);
        final TargetBenchmarkResult b = targets.get (j);
        if (!a.target ().style ().equals (b.target ().style ()))
          continue;
        final ICommonsList <SvrlSummary> aOutA = a.getDocumentOutputs ();
        final ICommonsList <SvrlSummary> aOutB = b.getDocumentOutputs ();
        if (aOutA == null || aOutB == null)
          continue;
        for (int k = 0; k < Math.min (aOutA.size (), aOutB.size ()); ++k)
        {
          final String sDigestA = aOutA.get (k).digest ();
          final String sDigestB = aOutB.get (k).digest ();
          if (sDigestA != null && sDigestB != null && !sDigestA.equals (sDigestB))
            ret.add ("[" +
                     (k < aDocumentNames.size () ? aDocumentNames.get (k) : "#" + (k + 1)) +
                     "] the SVRL of " +
                     a.target ().getID () +
                     " and " +
                     b.target ().getID () +
                     " differs");
        }
      }
    return ret;
  }
}
