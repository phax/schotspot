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

import java.util.Arrays;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.result.model.ExpressionProfile;
import com.helger.schotspot.result.model.ExpressionRef;

/**
 * The mutable cost of one profiled item: totals of the current round, totals of the current
 * document (for the JFR event) and the totals of all finished rounds.
 *
 * @author Philip Helger
 */
@NotThreadSafe
final class ProfileAccumulator
{
  private final ExpressionRef m_aRef;
  private long m_nEvaluations;
  private long m_nSteps;
  private long m_nNanos;
  private long m_nAllocated;
  private long m_nMatches;
  private String m_sError;
  private long m_nDocEvaluations;
  private long m_nDocSteps;
  private long m_nDocNanos;
  private long m_nDocAllocated;
  // One entry per finished round: evaluations, steps, nanos, allocated, matches
  private final ICommonsList <long []> m_aRounds = new CommonsArrayList <> ();

  ProfileAccumulator (@NonNull final ExpressionRef aRef)
  {
    m_aRef = aRef;
  }

  private static long _median (final long @NonNull [] aValues)
  {
    final long [] aSorted = aValues.clone ();
    Arrays.sort (aSorted);
    return aSorted[aSorted.length / 2];
  }

  @NonNull
  ExpressionRef getRef ()
  {
    return m_aRef;
  }

  void add (final long nSteps, final long nNanos, final long nAllocated)
  {
    m_nEvaluations++;
    m_nSteps += nSteps;
    m_nNanos += nNanos;
    m_nAllocated += nAllocated;
    m_nDocEvaluations++;
    m_nDocSteps += nSteps;
    m_nDocNanos += nNanos;
    m_nDocAllocated += nAllocated;
  }

  void addMatch ()
  {
    m_nMatches++;
  }

  /**
   * Remember why the item cannot be measured. Only the first message is kept.
   */
  void setError (@Nullable final String sError)
  {
    if (m_sError == null)
      m_sError = StringHelper.getNotNull (sError, "unknown error");
  }

  @Nullable
  String getError ()
  {
    return m_sError;
  }

  long getDocEvaluations ()
  {
    return m_nDocEvaluations;
  }

  /**
   * Fill the JFR event with the totals of the current document.
   */
  void fillEvent (@NonNull final ExpressionEvaluationEvent aEvent)
  {
    aEvent.m_sPattern = m_aRef.patternID ();
    aEvent.m_sRule = m_aRef.ruleID ();
    aEvent.m_sAssertID = m_aRef.assertID ();
    aEvent.m_sKind = m_aRef.kind ().getID ();
    aEvent.m_sExpression = m_aRef.expression ();
    aEvent.m_sXsltLocation = m_aRef.xsltLocation ();
    aEvent.m_nEvaluations = m_nDocEvaluations;
    aEvent.m_nSteps = m_nDocSteps;
    aEvent.m_nNanos = m_nDocNanos;
    aEvent.m_nAllocatedBytes = m_nDocAllocated;
  }

  void resetDocument ()
  {
    m_nDocEvaluations = 0;
    m_nDocSteps = 0;
    m_nDocNanos = 0;
    m_nDocAllocated = 0;
  }

  /**
   * Forget everything measured so far, including the finished rounds.
   */
  void resetAll ()
  {
    m_nEvaluations = 0;
    m_nSteps = 0;
    m_nNanos = 0;
    m_nAllocated = 0;
    m_nMatches = 0;
    m_aRounds.clear ();
    resetDocument ();
  }

  /**
   * Add empty rounds, for an item first seen after some rounds were finished.
   *
   * @param nCount
   *        round count
   */
  void addEmptyRounds (final int nCount)
  {
    for (int i = 0; i < nCount; ++i)
      m_aRounds.add (new long [5]);
  }

  void endRound ()
  {
    m_aRounds.add (new long [] { m_nEvaluations, m_nSteps, m_nNanos, m_nAllocated, m_nMatches });
    m_nEvaluations = 0;
    m_nSteps = 0;
    m_nNanos = 0;
    m_nAllocated = 0;
    m_nMatches = 0;
  }

  /**
   * @param bAllocationMeasured
   *        <code>true</code> if the allocated bytes were measured.
   * @return The profile over the finished rounds: counts of the last round, times and bytes as
   *         median. Never <code>null</code>.
   */
  @NonNull
  ExpressionProfile getAsProfile (final boolean bAllocationMeasured)
  {
    if (m_aRounds.isEmpty ())
      return new ExpressionProfile (m_aRef, 0, 0, 0, bAllocationMeasured ? 0 : -1, 0, true, m_sError);

    final long [] aLast = m_aRounds.getLastOrNull ();
    boolean bDeterministic = true;
    final long [] aNanos = new long [m_aRounds.size ()];
    final long [] aAllocated = new long [m_aRounds.size ()];
    for (int i = 0; i < aNanos.length; ++i)
    {
      final long [] aRound = m_aRounds.get (i);
      if (aRound[0] != aLast[0] || aRound[1] != aLast[1])
        bDeterministic = false;
      aNanos[i] = aRound[2];
      aAllocated[i] = aRound[3];
    }
    return new ExpressionProfile (m_aRef,
                                  aLast[0],
                                  aLast[1],
                                  _median (aNanos),
                                  bAllocationMeasured ? _median (aAllocated) : -1,
                                  aLast[4],
                                  bDeterministic,
                                  m_sError);
  }
}
