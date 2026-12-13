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
 * The location of one profiled cost item: an XPath expression of the Schematron, or a part of the
 * XSLT generated from it. Patterns and rules without <code>id</code> are labelled <code>#n</code>
 * (1-based position among the non-abstract patterns and groups, respectively among all rules of the
 * pattern).
 *
 * @param kind
 *        What is measured. Never <code>null</code>.
 * @param expression
 *        The expression text as written (for the pipeline kinds: in the generated XSLT). Never
 *        <code>null</code>.
 * @param patternID
 *        The ID or label of the enclosing pattern or group. <code>null</code> for a let of the
 *        schema and for the pipeline kinds.
 * @param ruleID
 *        The ID or label of the enclosing rule. <code>null</code> for the kinds outside a rule.
 * @param index
 *        <code>0</code> for a rule context and for the pipeline kinds, else the 1-based position of
 *        the let respectively the assert/report within its rule, pattern or schema.
 * @param assertID
 *        The ID of the assert or report, if any. May be <code>null</code>.
 * @param xsltLocation
 *        For the pipeline kinds: where the expression is in the generated XSLT, e.g.
 *        <code>xsl:when/@test</code>. <code>null</code> for the Schematron kinds.
 * @author Philip Helger
 */
public record ExpressionRef (@NonNull EExpressionKind kind,
                             @NonNull String expression,
                             @Nullable String patternID,
                             @Nullable String ruleID,
                             int index,
                             @Nullable String assertID,
                             @Nullable String xsltLocation)
{
  public ExpressionRef
  {
    ValueEnforcer.notNull (kind, "Kind");
    ValueEnforcer.notNull (expression, "Expression");
    ValueEnforcer.isGE0 (index, "Index");
    if (kind.isInRule ())
    {
      ValueEnforcer.notNull (patternID, "PatternID");
      ValueEnforcer.notNull (ruleID, "RuleID");
    }
    if (!kind.isSchematron ())
      ValueEnforcer.notNull (xsltLocation, "XsltLocation");
  }

  /**
   * Create the reference of an expression in a rule.
   *
   * @param eKind
   *        {@link EExpressionKind#RULE_CONTEXT}, {@link EExpressionKind#LET_VALUE} or
   *        {@link EExpressionKind#TEST}. May not be <code>null</code>.
   * @param sExpression
   *        The expression. May not be <code>null</code>.
   * @param sPatternID
   *        The pattern ID or label. May not be <code>null</code>.
   * @param sRuleID
   *        The rule ID or label. May not be <code>null</code>.
   * @param nIndex
   *        0 for the context, else the 1-based position.
   * @param sAssertID
   *        The ID of the assert or report. May be <code>null</code>.
   * @return The reference. Never <code>null</code>.
   */
  @NonNull
  public static ExpressionRef createInRule (@NonNull final EExpressionKind eKind,
                                            @NonNull final String sExpression,
                                            @NonNull final String sPatternID,
                                            @NonNull final String sRuleID,
                                            final int nIndex,
                                            @Nullable final String sAssertID)
  {
    return new ExpressionRef (eKind, sExpression, sPatternID, sRuleID, nIndex, sAssertID, null);
  }

  /**
   * Create the reference of a let of the schema or of a pattern.
   *
   * @param sExpression
   *        The expression. May not be <code>null</code>.
   * @param sPatternID
   *        The pattern ID or label, <code>null</code> for a let of the schema.
   * @param nIndex
   *        The 1-based position among the lets of the schema respectively the pattern.
   * @return The reference. Never <code>null</code>.
   */
  @NonNull
  public static ExpressionRef createGlobalLet (@NonNull final String sExpression,
                                               @Nullable final String sPatternID,
                                               final int nIndex)
  {
    return new ExpressionRef (EExpressionKind.GLOBAL_LET_VALUE, sExpression, sPatternID, null, nIndex, null, null);
  }

  /**
   * Create the reference of a part of the generated XSLT.
   *
   * @param eKind
   *        {@link EExpressionKind#PIPELINE_MATCH} or {@link EExpressionKind#PIPELINE_EXPRESSION}.
   *        May not be <code>null</code>.
   * @param sExpression
   *        The expression or match pattern. May not be <code>null</code>.
   * @param sXsltLocation
   *        The location in the generated XSLT. May not be <code>null</code>.
   * @return The reference. Never <code>null</code>.
   */
  @NonNull
  public static ExpressionRef createPipeline (@NonNull final EExpressionKind eKind,
                                              @NonNull final String sExpression,
                                              @NonNull final String sXsltLocation)
  {
    return new ExpressionRef (eKind, sExpression, null, null, 0, null, sXsltLocation);
  }

  /**
   * @return A key that identifies the location across runs of the same Schematron, e.g.
   *         <code>p1/r1/test#2</code>, <code>schema/global-let-value#1</code> or
   *         <code>pipeline-expression/xsl:when/@test/...</code>. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getKey ()
  {
    if (!kind.isSchematron ())
      return kind.getID () + "/" + xsltLocation + "/" + expression;
    final String sBase = kind.isInRule () ? patternID + "/" + ruleID + "/" + kind.getID ()
                                          : (patternID != null ? patternID : "schema") + "/" + kind.getID ();
    return index == 0 ? sBase : sBase + "#" + index;
  }

  /**
   * @return A short human readable description of the location, e.g.
   *         <code>pattern 'p1', rule 'r1', test #2 of 'BR-01'</code>. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getDisplayLocation ()
  {
    final StringBuilder aSB = new StringBuilder ();
    if (!kind.isSchematron ())
      aSB.append ("generated XSLT, ").append (xsltLocation);
    else
    {
      if (kind.isInRule ())
        aSB.append ("pattern '").append (patternID).append ("', rule '").append (ruleID).append ("', ").append (kind.getID ());
      else
        if (patternID != null)
          aSB.append ("pattern '").append (patternID).append ("', let");
        else
          aSB.append ("schema, let");
      if (index > 0)
        aSB.append (" #").append (index);
      if (assertID != null)
        aSB.append (" of '").append (assertID).append ("'");
    }
    return aSB.toString ();
  }
}
