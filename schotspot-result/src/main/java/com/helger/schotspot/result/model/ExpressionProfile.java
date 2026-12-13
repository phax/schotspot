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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.enforce.ValueEnforcer;

/**
 * The measured cost of one profiled item over all documents. The costs are exclusive: the cost of
 * the items evaluated within this one (a lazily evaluated let, a global variable read for the first
 * time) is counted with those and not here. The cost of the stylesheet functions and templates that
 * an item calls is counted with the item.
 *
 * @param ref
 *        The item. Never <code>null</code>.
 * @param evaluations
 *        How often it was evaluated (for the match kinds: how often the pattern was tested against a
 *        node).
 * @param steps
 *        The phoxtrot steps of all evaluations - the deterministic measure of the work.
 * @param nanos
 *        The time of all evaluations (median over the measured rounds).
 * @param allocatedBytes
 *        The bytes allocated by all evaluations (median over the measured rounds), or
 *        <code>-1</code> if not measured.
 * @param matchCount
 *        For the match kinds: the number of nodes the pattern matched. <code>0</code> for all
 *        others.
 * @param deterministic
 *        <code>true</code> if evaluations and steps were equal in all measured rounds.
 * @param errorMessage
 *        Why the item could not be measured, e.g. because it was not found in the generated XSLT.
 *        <code>null</code> if there was no problem.
 * @author Philip Helger
 */
public record ExpressionProfile (@NonNull ExpressionRef ref,
                                 long evaluations,
                                 long steps,
                                 long nanos,
                                 long allocatedBytes,
                                 long matchCount,
                                 boolean deterministic,
                                 @Nullable String errorMessage)
{
  public ExpressionProfile
  {
    ValueEnforcer.notNull (ref, "Ref");
  }
}
