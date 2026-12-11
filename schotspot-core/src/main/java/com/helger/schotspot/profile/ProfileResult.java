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
package com.helger.schotspot.profile;

import java.util.Comparator;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.model.EDispatchStyle;

/**
 * The per-expression profile of a Schematron for one dispatch style.
 *
 * @param style
 *        The dispatch style that was emulated. Never <code>null</code>.
 * @param measuredRounds
 *        The number of measured rounds.
 * @param attributesVisited
 *        <code>true</code> if attribute nodes were matched against the rule contexts.
 * @param allocationMeasured
 *        <code>true</code> if the allocated bytes were measured.
 * @param expressions
 *        The profile of every profiled expression in document order. Never <code>null</code>.
 * @param documents
 *        The profile of every document. Never <code>null</code>.
 * @author Philip Helger
 */
public record ProfileResult (@NonNull EDispatchStyle style,
                             int measuredRounds,
                             boolean attributesVisited,
                             boolean allocationMeasured,
                             @NonNull ICommonsList <ExpressionProfile> expressions,
                             @NonNull ICommonsList <DocumentProfile> documents)
{
  public ProfileResult
  {
    ValueEnforcer.notNull (style, "Style");
    ValueEnforcer.notNull (expressions, "Expressions");
    ValueEnforcer.notNull (documents, "Documents");
    expressions = new CommonsArrayList <> (expressions);
    documents = new CommonsArrayList <> (documents);
  }

  /**
   * @return The sum of the steps of all expressions.
   */
  public long getTotalSteps ()
  {
    long ret = 0;
    for (final ExpressionProfile aProfile : expressions)
      ret += aProfile.steps ();
    return ret;
  }

  /**
   * @return The sum of the times of all expressions.
   */
  public long getTotalNanos ()
  {
    long ret = 0;
    for (final ExpressionProfile aProfile : expressions)
      ret += aProfile.nanos ();
    return ret;
  }

  /**
   * @return The sum of the evaluations of all expressions.
   */
  public long getTotalEvaluations ()
  {
    long ret = 0;
    for (final ExpressionProfile aProfile : expressions)
      ret += aProfile.evaluations ();
    return ret;
  }

  /**
   * @return <code>true</code> if every expression was deterministic over the measured rounds.
   */
  public boolean isDeterministic ()
  {
    return expressions.containsNone (x -> !x.deterministic ());
  }

  /**
   * @param nMax
   *        The maximum number of entries, &gt; 0.
   * @return The most expensive expressions by phoxtrot steps (ties by time), most expensive first.
   *         Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ExpressionProfile> getTopBySteps (final int nMax)
  {
    ValueEnforcer.isGT0 (nMax, "Max");
    final ICommonsList <ExpressionProfile> ret = expressions.getClone ();
    ret.sort (Comparator.comparingLong (ExpressionProfile::steps)
                        .thenComparingLong (ExpressionProfile::nanos)
                        .reversed ());
    return new CommonsArrayList <> (ret.subList (0, Math.min (nMax, ret.size ())));
  }
}
