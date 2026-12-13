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
import java.util.function.Predicate;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;

/**
 * The profile of a Schematron for one dispatch style: the XSLT that ph-schematron generates for the
 * style, run on phoxtrot with expression tracing, its costs mapped back to the Schematron.
 *
 * @param style
 *        The dispatch style. Never <code>null</code>.
 * @param measuredRounds
 *        The number of measured rounds.
 * @param allocationMeasured
 *        <code>true</code> if the allocated bytes were measured.
 * @param expressions
 *        The profile of every item: the Schematron expressions in document order, then the parts
 *        of the generated XSLT in the order of their first evaluation. Never <code>null</code>.
 * @param documents
 *        The profile of every document. Never <code>null</code>.
 * @author Philip Helger
 */
public record ProfileResult (@NonNull ResultStyle style,
                             int measuredRounds,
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
   * @return The sum of the steps of all items.
   */
  public long getTotalSteps ()
  {
    long ret = 0;
    for (final ExpressionProfile aProfile : expressions)
      ret += aProfile.steps ();
    return ret;
  }

  /**
   * @return The sum of the steps of the Schematron expressions, without the generated XSLT.
   */
  public long getSchematronSteps ()
  {
    long ret = 0;
    for (final ExpressionProfile aProfile : expressions)
      if (aProfile.ref ().kind ().isSchematron ())
        ret += aProfile.steps ();
    return ret;
  }

  /**
   * @return The sum of the times of all items.
   */
  public long getTotalNanos ()
  {
    long ret = 0;
    for (final ExpressionProfile aProfile : expressions)
      ret += aProfile.nanos ();
    return ret;
  }

  /**
   * @return The sum of the transformation times of all documents (last measured round).
   */
  public long getTotalDocumentNanos ()
  {
    long ret = 0;
    for (final DocumentProfile aDoc : documents)
      ret += aDoc.nanos ();
    return ret;
  }

  /**
   * @return The sum of the evaluations of all items.
   */
  public long getTotalEvaluations ()
  {
    long ret = 0;
    for (final ExpressionProfile aProfile : expressions)
      ret += aProfile.evaluations ();
    return ret;
  }

  /**
   * @return <code>true</code> if every item was deterministic over the measured rounds.
   */
  public boolean isDeterministic ()
  {
    return expressions.containsNone (x -> !x.deterministic ());
  }

  /**
   * @param aFilter
   *        The items to consider. May not be <code>null</code>.
   * @param nMax
   *        The maximum number of entries, &gt; 0.
   * @return The most expensive items by phoxtrot steps (ties by time), most expensive first. Never
   *         <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <ExpressionProfile> getTopBySteps (@NonNull final Predicate <? super ExpressionProfile> aFilter,
                                                        final int nMax)
  {
    ValueEnforcer.notNull (aFilter, "Filter");
    ValueEnforcer.isGT0 (nMax, "Max");
    final ICommonsList <ExpressionProfile> ret = expressions.getAll (aFilter);
    ret.sort (Comparator.comparingLong (ExpressionProfile::steps)
                        .thenComparingLong (ExpressionProfile::nanos)
                        .reversed ());
    return new CommonsArrayList <> (ret.subList (0, Math.min (nMax, ret.size ())));
  }
}
