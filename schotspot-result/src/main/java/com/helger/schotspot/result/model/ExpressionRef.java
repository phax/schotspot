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

import com.helger.annotation.Nonempty;
import com.helger.base.enforce.ValueEnforcer;

/**
 * The location of one profiled XPath expression in a Schematron. Patterns and rules without
 * <code>id</code> are labelled <code>#n</code> (1-based position among the non-abstract patterns
 * and groups, respectively among all rules of the pattern).
 *
 * @param kind
 *        The attribute that holds the expression. Never <code>null</code>.
 * @param expression
 *        The expression text as read. Never <code>null</code>.
 * @param patternID
 *        The ID or label of the enclosing pattern or group. Never <code>null</code>.
 * @param ruleID
 *        The ID or label of the enclosing rule. Never <code>null</code>.
 * @param indexInRule
 *        <code>0</code> for the rule context, else the 1-based position of the let respectively the
 *        assert/report within the rule.
 * @param assertID
 *        The ID of the assert or report, if any. May be <code>null</code>.
 * @author Philip Helger
 */
public record ExpressionRef (@NonNull EExpressionKind kind,
                             @NonNull String expression,
                             @NonNull String patternID,
                             @NonNull String ruleID,
                             int indexInRule,
                             @Nullable String assertID)
{
  public ExpressionRef
  {
    ValueEnforcer.notNull (kind, "Kind");
    ValueEnforcer.notNull (expression, "Expression");
    ValueEnforcer.notNull (patternID, "PatternID");
    ValueEnforcer.notNull (ruleID, "RuleID");
    ValueEnforcer.isGE0 (indexInRule, "IndexInRule");
  }

  /**
   * @return A key that identifies the location across runs of the same Schematron, e.g.
   *         <code>p1/r1/test#2</code>. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getKey ()
  {
    final String sBase = patternID + "/" + ruleID + "/" + kind.getID ();
    return indexInRule == 0 ? sBase : sBase + "#" + indexInRule;
  }

  /**
   * @return A short human readable description of the location, e.g.
   *         <code>pattern 'p1', rule 'r1', test of 'BR-01'</code>. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getDisplayLocation ()
  {
    final StringBuilder aSB = new StringBuilder ();
    aSB.append ("pattern '").append (patternID).append ("', rule '").append (ruleID).append ("', ").append (kind.getID ());
    if (indexInRule > 0)
      aSB.append (" #").append (indexInRule);
    if (assertID != null)
      aSB.append (" of '").append (assertID).append ("'");
    return aSB.toString ();
  }
}
