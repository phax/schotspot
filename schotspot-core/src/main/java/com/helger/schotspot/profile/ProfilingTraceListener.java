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
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.phoxtrot.xdm.IXdmItem;
import com.helger.phoxtrot.xslt.IXsltTraceListener;
import com.helger.phoxtrot.xslt.XsltTraceExpression;
import com.helger.phoxtrot.xslt.XsltTraceFunction;
import com.helger.phoxtrot.xslt.XsltTraceTemplate;
import com.helger.phoxtrot.xslt.XsltTraceVariable;
import com.helger.schotspot.profile.XsltProfileMapping.RuleEntry;
import com.helger.schotspot.profile.XsltProfileMapping.TemplateKey;
import com.helger.schotspot.result.model.EExpressionKind;
import com.helger.schotspot.result.model.ExpressionRef;
import com.sun.management.ThreadMXBean;

/**
 * The phoxtrot trace listener of the profiler. It books the exclusive cost of every pattern match,
 * expression evaluation and global variable evaluation on a {@link ProfileAccumulator}:
 * <ul>
 * <li>A call that {@link XsltProfileMapping} maps to a Schematron expression is always booked on
 * it.</li>
 * <li>Any other call (a part of the generated XSLT) is booked on a pipeline item of its own if no
 * booked call encloses it; else it is part of the enclosing call. So the functions and templates
 * that a Schematron test calls count with the test, and the nested parts of a pipeline expression
 * with that expression.</li>
 * </ul>
 * A booked call gets its steps (from the leave call), its time and its allocated bytes (the
 * listener runs on the thread of the transformation) minus those of the booked calls nested in it.
 *
 * @author Philip Helger
 */
@NotThreadSafe
final class ProfilingTraceListener implements IXsltTraceListener
{
  /** A booked call in progress */
  private static final class Frame
  {
    private ProfileAccumulator m_aAcc;
    private long m_nStartNanos;
    private long m_nStartAllocated;
    private long m_nNestedSteps;
    private long m_nNestedNanos;
    private long m_nNestedAllocated;
  }

  /** A template or function in progress, with the evaluation counters of a rule template */
  private static final class Context
  {
    private RuleEntry m_aRule;
    private int [] m_aCounts = new int [0];

    void set (@Nullable final RuleEntry aRule)
    {
      m_aRule = aRule;
      if (aRule != null)
      {
        final int nCount = aRule.getKeyCount ();
        if (m_aCounts.length < nCount)
          m_aCounts = new int [nCount];
        else
          Arrays.fill (m_aCounts, 0, nCount, 0);
      }
    }
  }

  /** What is known about an expression of the generated XSLT */
  private static final class ExpressionInfo
  {
    private final String m_sLocation;
    private final String m_sKey;
    private final String m_sSource;

    ExpressionInfo (@NonNull final XsltTraceExpression aExpression)
    {
      m_sLocation = XsltProfileMapping.getDisplayName (aExpression.elementName ()) +
                    (aExpression.attributeName () != null ? "/@" + aExpression.attributeName ().getEQName ()
                                                          : "/text()");
      m_sSource = aExpression.source ();
      m_sKey = XsltProfileMapping.getExpressionKey (m_sLocation, m_sSource);
    }
  }

  /** What is known about a template */
  private record TemplateInfo (@Nullable RuleEntry rule, @Nullable String location)
  {}

  /** The accumulator of a global variable; <code>null</code> inside if it is no let */
  private record VariableInfo (@Nullable ProfileAccumulator acc)
  {}

  private final XsltProfileMapping m_aMapping;
  private final ThreadMXBean m_aThreadBean;
  private final ICommonsOrderedMap <String, ProfileAccumulator> m_aPipelineAccs = new CommonsLinkedHashMap <> ();
  private final ICommonsMap <XsltTraceExpression, ExpressionInfo> m_aExpressions = new CommonsHashMap <> ();
  private final ICommonsMap <XsltTraceTemplate, TemplateInfo> m_aTemplates = new CommonsHashMap <> ();
  private final ICommonsMap <XsltTraceVariable, VariableInfo> m_aVariables = new CommonsHashMap <> ();
  private Frame [] m_aFrames = new Frame [64];
  private int m_nFrameDepth;
  // Per enter call: true if it was booked
  private boolean [] m_aBooked = new boolean [64];
  private int m_nCallDepth;
  private Context [] m_aContexts = new Context [64];
  private int m_nContextDepth;
  private long m_nDocSteps;
  private int m_nFinishedRounds;

  ProfilingTraceListener (@NonNull final XsltProfileMapping aMapping, @Nullable final ThreadMXBean aThreadBean)
  {
    m_aMapping = aMapping;
    m_aThreadBean = aThreadBean;
  }

  private long _getAllocated ()
  {
    return m_aThreadBean == null ? 0 : m_aThreadBean.getCurrentThreadAllocatedBytes ();
  }

  @NonNull
  private ProfileAccumulator _getPipelineAcc (@NonNull final EExpressionKind eKind,
                                              @NonNull final String sLocation,
                                              @NonNull final String sSource)
  {
    final String sKey = eKind.getID () + "|" + XsltProfileMapping.getExpressionKey (sLocation, sSource);
    ProfileAccumulator ret = m_aPipelineAccs.get (sKey);
    if (ret == null)
    {
      ret = new ProfileAccumulator (ExpressionRef.createPipeline (eKind, sSource, sLocation));
      ret.addEmptyRounds (m_nFinishedRounds);
      m_aPipelineAccs.put (sKey, ret);
    }
    return ret;
  }

  private void _pushCall (final boolean bBooked)
  {
    if (m_nCallDepth == m_aBooked.length)
      m_aBooked = Arrays.copyOf (m_aBooked, m_nCallDepth * 2);
    m_aBooked[m_nCallDepth++] = bBooked;
  }

  /**
   * Start a booked call. Time and allocation are read last, so that the work of the listener is
   * not counted.
   */
  private void _enterBooked (@NonNull final ProfileAccumulator aAcc)
  {
    _pushCall (true);
    if (m_nFrameDepth == m_aFrames.length)
      m_aFrames = Arrays.copyOf (m_aFrames, m_nFrameDepth * 2);
    Frame aFrame = m_aFrames[m_nFrameDepth];
    if (aFrame == null)
    {
      aFrame = new Frame ();
      m_aFrames[m_nFrameDepth] = aFrame;
    }
    m_nFrameDepth++;
    aFrame.m_aAcc = aAcc;
    aFrame.m_nNestedSteps = 0;
    aFrame.m_nNestedNanos = 0;
    aFrame.m_nNestedAllocated = 0;
    aFrame.m_nStartAllocated = _getAllocated ();
    aFrame.m_nStartNanos = System.nanoTime ();
  }

  /**
   * Start a call of the generated XSLT: booked on its own pipeline item if no booked call encloses
   * it, else part of the enclosing one.
   */
  private void _enterPipeline (@NonNull final EExpressionKind eKind,
                               @NonNull final String sLocation,
                               @NonNull final String sSource)
  {
    if (m_nFrameDepth == 0)
      _enterBooked (_getPipelineAcc (eKind, sLocation, sSource));
    else
      _pushCall (false);
  }

  /**
   * End the current call.
   *
   * @return The accumulator if the call was booked, else <code>null</code>.
   */
  @Nullable
  private ProfileAccumulator _leave (final long nSteps)
  {
    final long nEndNanos = System.nanoTime ();
    final long nEndAllocated = _getAllocated ();
    if (m_nCallDepth == 0 || !m_aBooked[--m_nCallDepth])
      return null;

    final Frame aFrame = m_aFrames[--m_nFrameDepth];
    final long nNanos = nEndNanos - aFrame.m_nStartNanos;
    final long nAllocated = nEndAllocated - aFrame.m_nStartAllocated;
    aFrame.m_aAcc.add (Math.max (0, nSteps - aFrame.m_nNestedSteps),
                       Math.max (0, nNanos - aFrame.m_nNestedNanos),
                       Math.max (0, nAllocated - aFrame.m_nNestedAllocated));
    if (m_nFrameDepth > 0)
    {
      final Frame aParent = m_aFrames[m_nFrameDepth - 1];
      aParent.m_nNestedSteps += nSteps;
      aParent.m_nNestedNanos += nNanos;
      aParent.m_nNestedAllocated += nAllocated;
    }
    else
      m_nDocSteps += nSteps;
    return aFrame.m_aAcc;
  }

  private void _pushContext (@Nullable final RuleEntry aRule)
  {
    if (m_nContextDepth == m_aContexts.length)
      m_aContexts = Arrays.copyOf (m_aContexts, m_nContextDepth * 2);
    Context aContext = m_aContexts[m_nContextDepth];
    if (aContext == null)
    {
      aContext = new Context ();
      m_aContexts[m_nContextDepth] = aContext;
    }
    m_nContextDepth++;
    aContext.set (aRule);
  }

  private void _popContext ()
  {
    if (m_nContextDepth > 0)
      m_nContextDepth--;
  }

  @NonNull
  private TemplateInfo _getTemplateInfo (@NonNull final XsltTraceTemplate aTemplate)
  {
    TemplateInfo ret = m_aTemplates.get (aTemplate);
    if (ret == null)
    {
      final String sMode = aTemplate.mode () == null ? XsltProfileMapping.UNNAMED_MODE : aTemplate.mode ().getClarkName ();
      final RuleEntry aRule = aTemplate.isTemplateRule () ? m_aMapping.getRule (new TemplateKey (sMode,
                                                                                                aTemplate.priority ()))
                                                          : null;
      // The match patterns of the other templates are booked without their mode: the ISO skeleton
      // traverses the document once per pattern, each time in its own mode with the same templates
      ret = new TemplateInfo (aRule, aRule == null && aTemplate.isTemplateRule () ? "xsl:template/@match" : null);
      m_aTemplates.put (aTemplate, ret);
    }
    return ret;
  }

  /**
   * Start a new document.
   */
  void startDocument ()
  {
    m_nDocSteps = 0;
    m_nFrameDepth = 0;
    m_nCallDepth = 0;
    m_nContextDepth = 0;
  }

  /**
   * @return The steps of all booked calls of the current document.
   */
  long getDocumentSteps ()
  {
    return m_nDocSteps;
  }

  /**
   * @param nFinishedRounds
   *        The number of measured rounds finished, so that a pipeline item seen for the first time
   *        gets empty entries for them.
   */
  void setFinishedRounds (final int nFinishedRounds)
  {
    m_nFinishedRounds = nFinishedRounds;
  }

  /**
   * @return The accumulators of the parts of the generated XSLT, in the order of their first
   *         booking. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  ICommonsList <ProfileAccumulator> getAllPipelineAccs ()
  {
    return new CommonsArrayList <> (m_aPipelineAccs.values ());
  }

  public boolean isTraceExpressions ()
  {
    return true;
  }

  public void onTemplateRuleEnter (@NonNull final XsltTraceTemplate aTemplate, @NonNull final IXdmItem aContextItem)
  {
    _pushContext (_getTemplateInfo (aTemplate).rule ());
  }

  public void onTemplateRuleLeave (@NonNull final XsltTraceTemplate aTemplate, @NonNull final IXdmItem aContextItem)
  {
    _popContext ();
  }

  public void onNamedTemplateEnter (@NonNull final XsltTraceTemplate aTemplate, @Nullable final IXdmItem aContextItem)
  {
    _pushContext (null);
  }

  public void onNamedTemplateLeave (@NonNull final XsltTraceTemplate aTemplate, @Nullable final IXdmItem aContextItem)
  {
    _popContext ();
  }

  public void onFunctionEnter (@NonNull final XsltTraceFunction aFunction)
  {
    _pushContext (null);
  }

  public void onFunctionLeave (@NonNull final XsltTraceFunction aFunction)
  {
    _popContext ();
  }

  public void onPatternMatchEnter (@NonNull final XsltTraceTemplate aTemplate, @NonNull final IXdmItem aItem)
  {
    final TemplateInfo aInfo = _getTemplateInfo (aTemplate);
    if (aInfo.rule () != null)
      _enterBooked (aInfo.rule ().getContextAcc ());
    else
      if (aInfo.location () != null)
        _enterPipeline (EExpressionKind.PIPELINE_MATCH, aInfo.location (), aTemplate.matchPattern ());
      else
        _pushCall (false);
  }

  public void onPatternMatchLeave (@NonNull final XsltTraceTemplate aTemplate,
                                   @NonNull final IXdmItem aItem,
                                   final boolean bMatched,
                                   final long nSteps)
  {
    final ProfileAccumulator aAcc = _leave (nSteps);
    if (bMatched && aAcc != null)
      aAcc.addMatch ();
  }

  public void onExpressionEnter (@NonNull final XsltTraceExpression aExpression)
  {
    ExpressionInfo aInfo = m_aExpressions.get (aExpression);
    if (aInfo == null)
    {
      aInfo = new ExpressionInfo (aExpression);
      m_aExpressions.put (aExpression, aInfo);
    }

    if (m_nContextDepth > 0)
    {
      final Context aContext = m_aContexts[m_nContextDepth - 1];
      if (aContext.m_aRule != null)
      {
        final int nKeyIndex = aContext.m_aRule.getKeyIndex (aInfo.m_sKey);
        if (nKeyIndex >= 0)
        {
          _enterBooked (aContext.m_aRule.getAcc (nKeyIndex, aContext.m_aCounts[nKeyIndex]++));
          return;
        }
      }
    }
    _enterPipeline (EExpressionKind.PIPELINE_EXPRESSION, aInfo.m_sLocation, aInfo.m_sSource);
  }

  public void onExpressionLeave (@NonNull final XsltTraceExpression aExpression, final long nSteps)
  {
    _leave (nSteps);
  }

  public void onGlobalVariableEnter (@NonNull final XsltTraceVariable aVariable)
  {
    VariableInfo aInfo = m_aVariables.get (aVariable);
    if (aInfo == null)
    {
      aInfo = new VariableInfo (m_aMapping.getGlobalLet (aVariable.name ().getClarkName ()));
      m_aVariables.put (aVariable, aInfo);
    }
    if (aInfo.acc () != null)
      _enterBooked (aInfo.acc ());
    else
      _pushCall (false);
  }

  public void onGlobalVariableLeave (@NonNull final XsltTraceVariable aVariable, final long nSteps)
  {
    _leave (nSteps);
  }
}
