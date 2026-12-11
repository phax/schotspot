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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.schotspot.model.ExpressionRef;

/**
 * The measured cost of one expression over all documents in one measured profiling round.
 *
 * @param ref
 *        The expression. Never <code>null</code>.
 * @param evaluations
 *        How often it was evaluated (for a rule context: how often it was tested against a node).
 * @param steps
 *        The phoxtrot steps of all evaluations - the deterministic measure of the work.
 * @param nanos
 *        The time of all evaluations (median over the measured rounds).
 * @param allocatedBytes
 *        The bytes allocated by all evaluations (median over the measured rounds), or
 *        <code>-1</code> if not measured.
 * @param trueCount
 *        For rule contexts: the number of nodes the context matched. For tests: the number of
 *        evaluations that were <code>true</code>. <code>0</code> for lets.
 * @param deterministic
 *        <code>true</code> if evaluations and steps were equal in all measured rounds.
 * @param errorMessage
 *        The first error if the expression could not be compiled or evaluated. <code>null</code>
 *        if there was none.
 * @author Philip Helger
 */
public record ExpressionProfile (@NonNull ExpressionRef ref,
                                 long evaluations,
                                 long steps,
                                 long nanos,
                                 long allocatedBytes,
                                 long trueCount,
                                 boolean deterministic,
                                 @Nullable String errorMessage)
{
  public ExpressionProfile
  {
    ValueEnforcer.notNull (ref, "Ref");
  }
}
