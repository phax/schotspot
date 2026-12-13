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
import com.helger.base.id.IHasID;
import com.helger.base.lang.EnumHelper;

/**
 * The places where the profiler measures cost: the expressions of the Schematron, and the parts of
 * the XSLT generated from it that belong to no Schematron expression (the work of the dispatch
 * style itself).
 *
 * @author Philip Helger
 */
public enum EExpressionKind implements IHasID <String>
{
  /** <code>sch:rule/@context</code> - matched as the pattern of an XSLT template rule */
  RULE_CONTEXT ("rule-context", true),
  /** <code>sch:rule/sch:let/@value</code> - a local variable, evaluated where it is first read */
  LET_VALUE ("let-value", true),
  /**
   * <code>sch:schema/sch:let/@value</code> or <code>sch:pattern/sch:let/@value</code> - a global
   * variable, evaluated once per document where it is first read
   */
  GLOBAL_LET_VALUE ("global-let-value", true),
  /** <code>sch:assert/@test</code> or <code>sch:report/@test</code> */
  TEST ("test", true),
  /**
   * The match pattern of a template of the generated XSLT that is no rule context: the traversal of
   * the document and the creation of locations. Equal patterns of all modes are one item.
   */
  PIPELINE_MATCH ("pipeline-match", false),
  /**
   * An expression of the generated XSLT outside the Schematron expressions: dispatch bookkeeping and
   * the creation of the SVRL output
   */
  PIPELINE_EXPRESSION ("pipeline-expression", false);

  private final String m_sID;
  private final boolean m_bSchematron;

  EExpressionKind (@NonNull @Nonempty final String sID, final boolean bSchematron)
  {
    m_sID = sID;
    m_bSchematron = bSchematron;
  }

  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_sID;
  }

  /**
   * @return <code>true</code> for an expression written in the Schematron, <code>false</code> for a
   *         part of the generated XSLT.
   */
  public boolean isSchematron ()
  {
    return m_bSchematron;
  }

  /**
   * @return <code>true</code> for the kinds that belong to a rule.
   */
  public boolean isInRule ()
  {
    return this == RULE_CONTEXT || this == LET_VALUE || this == TEST;
  }

  @Nullable
  public static EExpressionKind getFromIDOrNull (@Nullable final String sID)
  {
    return EnumHelper.getFromIDOrNull (EExpressionKind.class, sID);
  }
}
