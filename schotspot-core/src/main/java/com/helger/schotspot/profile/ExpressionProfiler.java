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

import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.wrapper.Wrapper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phoxtrot.xdm.IXdmNode;
import com.helger.phoxtrot.xdm.XdmParser;
import com.helger.phoxtrot.xdm.XdmQName;
import com.helger.phoxtrot.xpath.CompiledXPath;
import com.helger.phoxtrot.xpath.XPathCompiler;
import com.helger.phoxtrot.xpath.context.DynamicContext;
import com.helger.phoxtrot.xpath.context.StaticContext;
import com.helger.phoxtrot.xpath.pattern.XsltPattern;
import com.helger.phoxtrot.xpath.pattern.XsltPatternParser;
import com.helger.phoxtrot.xpath.value.XdmSequence;
import com.helger.phoxtrot.xslt.XsltCompileOptions;
import com.helger.phoxtrot.xslt.XsltCompiler;
import com.helger.phoxtrot.xslt.XsltEvaluation;
import com.helger.phoxtrot.xslt.XsltExecutable;
import com.helger.phoxtrot.xslt.XsltTransformRequest;
import com.helger.phoxtrot.xslt.compile.FileResourceResolver;
import com.helger.schematron.model.AbstractPSPatternLike;
import com.helger.schematron.model.PSAssertReport;
import com.helger.schematron.model.PSGroup;
import com.helger.schematron.model.PSLet;
import com.helger.schematron.model.PSRule;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.result.model.DocumentProfile;
import com.helger.schotspot.result.model.EExpressionKind;
import com.helger.schotspot.result.model.ExpressionProfile;
import com.helger.schotspot.result.model.ExpressionRef;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.schematron.QNameHelper;
import com.helger.schotspot.schematron.SchematronModel;
import com.sun.management.ThreadMXBean;

/**
 * Measures the cost of every rule context, rule let and assert/report test of a Schematron on a
 * set of documents, with phoxtrot. It evaluates the preprocessed Schematron the way the chosen
 * {@link EDispatchStyle} applies it:
 * <ul>
 * <li>{@link EDispatchStyle#ISO}: per pattern, every node is matched against the rules of the
 * pattern in order; the first matching rule fires, the later rules are not matched.</li>
 * <li>{@link EDispatchStyle#SCHXSLT2}: one traversal; per node, every rule of every pattern is
 * matched in document order; the first matching rule of a pattern fires, later matching rules of
 * the same pattern are suppressed (but their contexts were evaluated). Rules of a
 * <code>sch:group</code> always fire.</li>
 * </ul>
 * The nodes are the document node, the elements and, if a rule context mentions them, the
 * attributes. Rule contexts are only matched where {@link XsltPattern#canMatch(com.helger.phoxtrot.xdm.IXdmItem)}
 * allows it, which approximates the indexed template dispatch of the XSLT processors. Global and
 * pattern lets are global variables of a generated stylesheet (see
 * {@link ProfilingStylesheetBuilder}); their cost counts with the first expression that uses them,
 * because they are evaluated lazily.
 * <p>
 * Per expression it records evaluations, phoxtrot steps (deterministic), nanoseconds and
 * allocated bytes (evaluation runs on the calling thread, so the thread allocation counter covers
 * it). Per document it records the IDs of the failed asserts and successful reports, so that the
 * profile can be checked against a real pipeline: the cost numbers are only meaningful while the
 * results are equal.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public final class ExpressionProfiler
{
  /** Mutable cost of one expression */
  private static final class Accumulator
  {
    private final ExpressionRef m_aRef;
    private long m_nEvaluations;
    private long m_nSteps;
    private long m_nNanos;
    private long m_nAllocated;
    private long m_nTrue;
    private String m_sError;
    // Per document, for the JFR event
    private long m_nDocEvaluations;
    private long m_nDocSteps;
    private long m_nDocNanos;
    private long m_nDocAllocated;
    // One entry per measured round: evaluations, steps, nanos, allocated, true
    private final ICommonsList <long []> m_aRounds = new CommonsArrayList <> ();

    Accumulator (@NonNull final ExpressionRef aRef)
    {
      m_aRef = aRef;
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

    void setError (@Nullable final String sError)
    {
      if (m_sError == null)
        m_sError = StringHelper.getNotNull (sError, "unknown error");
    }

    void resetDocument ()
    {
      m_nDocEvaluations = 0;
      m_nDocSteps = 0;
      m_nDocNanos = 0;
      m_nDocAllocated = 0;
    }

    void reset ()
    {
      m_nEvaluations = 0;
      m_nSteps = 0;
      m_nNanos = 0;
      m_nAllocated = 0;
      m_nTrue = 0;
    }

    void endRound ()
    {
      m_aRounds.add (new long [] { m_nEvaluations, m_nSteps, m_nNanos, m_nAllocated, m_nTrue });
      reset ();
    }
  }

  private record CompiledLet (@NonNull XdmQName name, @NonNull CompiledXPath expr, @NonNull Accumulator acc)
  {}

  private record CompiledTest (@NonNull PSAssertReport assertReport,
                               @NonNull String resultID,
                               @NonNull CompiledXPath expr,
                               @NonNull Accumulator acc)
  {}

  private record CompiledRule (int patternIndex,
                               boolean group,
                               @NonNull XsltPattern context,
                               @NonNull Accumulator contextAcc,
                               @NonNull ICommonsList <CompiledLet> lets,
                               @NonNull ICommonsList <CompiledTest> tests)
  {}

  private final SchematronModel m_aModel;
  private final EDispatchStyle m_eStyle;
  private final ThreadMXBean m_aThreadBean;
  private final ICommonsList <Accumulator> m_aAccumulators = new CommonsArrayList <> ();
  // Rules per pattern (0-based pattern index) and all rules in document order
  private final ICommonsList <ICommonsList <CompiledRule>> m_aRulesByPattern = new CommonsArrayList <> ();
  private final ICommonsList <CompiledRule> m_aAllRules = new CommonsArrayList <> ();
  private XsltExecutable m_aExecutable;
  private boolean m_bVisitAttributes;
  private boolean m_bEmitEvents;

  /**
   * Constructor
   *
   * @param aModel
   *        The Schematron. May not be <code>null</code>.
   * @param eStyle
   *        The dispatch style to emulate. May not be <code>null</code>.
   * @param bMeasureAllocation
   *        <code>true</code> to measure allocated bytes, if the JVM supports it.
   */
  public ExpressionProfiler (@NonNull final SchematronModel aModel,
                             @NonNull final EDispatchStyle eStyle,
                             final boolean bMeasureAllocation)
  {
    ValueEnforcer.notNull (aModel, "Model");
    ValueEnforcer.notNull (eStyle, "Style");
    m_aModel = aModel;
    m_eStyle = eStyle;
    ThreadMXBean aBean = null;
    if (bMeasureAllocation &&
        ManagementFactory.getThreadMXBean () instanceof final ThreadMXBean aSunBean &&
        aSunBean.isThreadAllocatedMemorySupported ())
    {
      if (!aSunBean.isThreadAllocatedMemoryEnabled ())
        aSunBean.setThreadAllocatedMemoryEnabled (true);
      aBean = aSunBean;
    }
    m_aThreadBean = aBean;
  }

  private long _getAllocated ()
  {
    return m_aThreadBean == null ? 0 : m_aThreadBean.getCurrentThreadAllocatedBytes ();
  }

  @NonNull
  private Accumulator _createAccumulator (@NonNull final ExpressionRef aRef)
  {
    final Accumulator ret = new Accumulator (aRef);
    m_aAccumulators.add (ret);
    return ret;
  }

  private void _compile ()
  {
    final String sStylesheet = ProfilingStylesheetBuilder.build (m_aModel.getPreprocessedSchema (),
                                                                 m_aModel.getQueryBinding (),
                                                                 m_eStyle);
    m_aExecutable = XsltCompiler.compile (sStylesheet,
                                          new XsltCompileOptions ().setBaseUri (m_aModel.getSchematronFile ()
                                                                                        .toURI ()
                                                                                        .toString ())
                                                                   .setResolver (FileResourceResolver.INSTANCE));

    final ICommonsList <AbstractPSPatternLike> aPatterns = new CommonsArrayList <> ();
    aPatterns.addAll (m_aModel.getPreprocessedSchema ().getAllPatterns ());
    aPatterns.addAll (m_aModel.getPreprocessedSchema ().getAllGroups ());
    aPatterns.removeIf (AbstractPSPatternLike::isAbstract);

    int nPatternIndex = 0;
    for (final AbstractPSPatternLike aPattern : aPatterns)
    {
      final String sPatternID = StringHelper.isNotEmpty (aPattern.getID ()) ? aPattern.getID () : "#" + (nPatternIndex + 1);
      final boolean bGroup = aPattern instanceof PSGroup;
      final ICommonsList <CompiledRule> aRules = new CommonsArrayList <> ();
      int nRuleIndex = 0;
      for (final PSRule aRule : aPattern.getAllRules ())
      {
        nRuleIndex++;
        final String sContext = aRule.getContext ();
        if (aRule.isAbstract () || StringHelper.isEmpty (sContext))
          continue;
        final String sRuleID = StringHelper.isNotEmpty (aRule.getID ()) ? aRule.getID () : "#" + nRuleIndex;
        if (sContext.contains ("@") || sContext.contains ("attribute"))
          m_bVisitAttributes = true;

        final Accumulator aContextAcc = _createAccumulator (new ExpressionRef (EExpressionKind.RULE_CONTEXT,
                                                                               sContext,
                                                                               sPatternID,
                                                                               sRuleID,
                                                                               0,
                                                                               null));
        final XsltPattern aContextPattern;
        try
        {
          aContextPattern = XsltPatternParser.parse (sContext, m_aExecutable.createStaticContext ());
        }
        catch (final RuntimeException ex)
        {
          aContextAcc.setError ("Rule context not compilable: " + ex.getMessage ());
          continue;
        }

        // Rule lets are declared one after the other, so each sees the earlier ones
        final StaticContext aRuleSC = m_aExecutable.createStaticContext ();
        final ICommonsList <CompiledLet> aLets = new CommonsArrayList <> ();
        boolean bRuleOK = true;
        int nLetIndex = 0;
        for (final PSLet aLet : aRule.getAllLets ())
        {
          nLetIndex++;
          final Accumulator aAcc = _createAccumulator (new ExpressionRef (EExpressionKind.LET_VALUE,
                                                                          StringHelper.getNotNull (aLet.getValue (), ""),
                                                                          sPatternID,
                                                                          sRuleID,
                                                                          nLetIndex,
                                                                          null));
          if (StringHelper.isEmpty (aLet.getValue ()))
          {
            aAcc.setError ("Lets with element content are not supported by the profiler");
            bRuleOK = false;
            continue;
          }
          try
          {
            final XdmQName aName = QNameHelper.getQName (aLet.getName (), aRuleSC);
            aLets.add (new CompiledLet (aName, XPathCompiler.compile (aLet.getValue (), aRuleSC), aAcc));
            aRuleSC.declareVariable (aName);
          }
          catch (final RuntimeException ex)
          {
            aAcc.setError ("Not compilable: " + ex.getMessage ());
            bRuleOK = false;
          }
        }

        final ICommonsList <CompiledTest> aTests = new CommonsArrayList <> ();
        int nTestIndex = 0;
        for (final PSAssertReport aAR : aRule.getAllAssertReports ())
        {
          nTestIndex++;
          final String sAssertID = StringHelper.isNotEmpty (aAR.getID ()) ? aAR.getID () : null;
          final Accumulator aAcc = _createAccumulator (new ExpressionRef (EExpressionKind.TEST,
                                                                          StringHelper.getNotNull (aAR.getTest (), ""),
                                                                          sPatternID,
                                                                          sRuleID,
                                                                          nTestIndex,
                                                                          sAssertID));
          // A result without ID gets a synthetic name containing "/#"
          final String sResultID = sAssertID != null ? sAssertID : sPatternID + "/" + sRuleID + "/#" + nTestIndex;
          try
          {
            aTests.add (new CompiledTest (aAR, sResultID, XPathCompiler.compile (aAR.getTest (), aRuleSC), aAcc));
          }
          catch (final RuntimeException ex)
          {
            aAcc.setError ("Not compilable: " + ex.getMessage ());
          }
        }
        if (bRuleOK)
        {
          final CompiledRule aCompiled = new CompiledRule (nPatternIndex, bGroup, aContextPattern, aContextAcc, aLets, aTests);
          aRules.add (aCompiled);
          m_aAllRules.add (aCompiled);
        }
      }
      m_aRulesByPattern.add (aRules);
      nPatternIndex++;
    }
  }

  /**
   * @return All nodes a rule context is matched against, in document order: the document node, the
   *         elements and, if needed, the attributes.
   */
  @NonNull
  private ICommonsList <IXdmNode> _getAllNodes (@NonNull final IXdmNode aDoc)
  {
    final ICommonsList <IXdmNode> ret = new CommonsArrayList <> ();
    final Deque <IXdmNode> aStack = new ArrayDeque <> ();
    aStack.push (aDoc);
    while (!aStack.isEmpty ())
    {
      final IXdmNode aNode = aStack.pop ();
      ret.add (aNode);
      if (m_bVisitAttributes && aNode.isElement ())
        for (int i = 0; i < aNode.getAttributeCount (); ++i)
          ret.add (aNode.getAttributeAtIndex (i));
      for (int i = aNode.getChildCount () - 1; i >= 0; --i)
      {
        final IXdmNode aChild = aNode.getChildAtIndex (i);
        if (aChild.isElement ())
          aStack.push (aChild);
      }
    }
    return ret;
  }

  /**
   * Match the context of a rule against a node.
   *
   * @return <code>true</code> if it matches.
   */
  private boolean _matches (@NonNull final CompiledRule aRule,
                            @NonNull final IXdmNode aNode,
                            @NonNull final DynamicContext aNodeCtx,
                            @NonNull final long [] aDocCost,
                            @NonNull final Wrapper <String> aDocError)
  {
    final long nSteps0 = aNodeCtx.getStepCount ();
    final long nAlloc0 = _getAllocated ();
    final long nStart = System.nanoTime ();
    boolean bMatches;
    try
    {
      bMatches = aRule.context ().matches (aNode, aNodeCtx);
    }
    catch (final RuntimeException ex)
    {
      aRule.contextAcc ().setError (ex.getMessage ());
      bMatches = false;
      if (aDocError.isNotSet ())
        aDocError.set (ex.getMessage ());
    }
    final long nNanos = System.nanoTime () - nStart;
    final long nSteps = aNodeCtx.getStepCount () - nSteps0;
    aDocCost[0] += nNanos;
    aDocCost[1] += nSteps;
    aRule.contextAcc ().add (nSteps, nNanos, _getAllocated () - nAlloc0);
    if (bMatches)
      aRule.contextAcc ().m_nTrue++;
    return bMatches;
  }

  /**
   * Fire a rule on a node: bind its lets and evaluate its tests.
   */
  private void _fire (@NonNull final CompiledRule aRule,
                      @NonNull final DynamicContext aNodeCtx,
                      @NonNull final List <String> aFired,
                      @NonNull final long [] aDocCost,
                      @NonNull final Wrapper <String> aDocError)
  {
    DynamicContext aRuleCtx = aNodeCtx;
    for (final CompiledLet aLet : aRule.lets ())
    {
      final long nSteps0 = aRuleCtx.getStepCount ();
      final long nAlloc0 = _getAllocated ();
      final long nStart = System.nanoTime ();
      XdmSequence aValue;
      try
      {
        aValue = aLet.expr ().evaluate (aRuleCtx);
      }
      catch (final RuntimeException ex)
      {
        aLet.acc ().setError (ex.getMessage ());
        if (aDocError.isNotSet ())
          aDocError.set (ex.getMessage ());
        aValue = XdmSequence.EMPTY;
      }
      final long nNanos = System.nanoTime () - nStart;
      final long nSteps = aRuleCtx.getStepCount () - nSteps0;
      aDocCost[0] += nNanos;
      aDocCost[1] += nSteps;
      aLet.acc ().add (nSteps, nNanos, _getAllocated () - nAlloc0);
      aRuleCtx = aRuleCtx.withVariable (aLet.name (), aValue);
    }
    for (final CompiledTest aTest : aRule.tests ())
    {
      final long nSteps0 = aRuleCtx.getStepCount ();
      final long nAlloc0 = _getAllocated ();
      final long nStart = System.nanoTime ();
      final boolean bResult;
      try
      {
        bResult = aTest.expr ().evaluateEffectiveBooleanValue (aRuleCtx);
      }
      catch (final RuntimeException ex)
      {
        aTest.acc ().setError (ex.getMessage ());
        if (aDocError.isNotSet ())
          aDocError.set (ex.getMessage ());
        continue;
      }
      final long nNanos = System.nanoTime () - nStart;
      final long nSteps = aRuleCtx.getStepCount () - nSteps0;
      aDocCost[0] += nNanos;
      aDocCost[1] += nSteps;
      aTest.acc ().add (nSteps, nNanos, _getAllocated () - nAlloc0);
      if (bResult)
        aTest.acc ().m_nTrue++;
      // Failed assert or successful report
      if (bResult == aTest.assertReport ().isReport ())
        aFired.add (aTest.resultID ());
    }
  }

  private void _emitEvents (@NonNull final File aXmlFile)
  {
    final boolean bEnabled = m_bEmitEvents && new ExpressionEvaluationEvent ().isEnabled ();
    for (final Accumulator aAcc : m_aAccumulators)
    {
      if (bEnabled && aAcc.m_nDocEvaluations > 0)
      {
        final ExpressionEvaluationEvent aEvent = new ExpressionEvaluationEvent ();
        aEvent.m_sStyle = m_eStyle.getID ();
        aEvent.m_sDocument = aXmlFile.getName ();
        aEvent.m_sPattern = aAcc.m_aRef.patternID ();
        aEvent.m_sRule = aAcc.m_aRef.ruleID ();
        aEvent.m_sAssertID = aAcc.m_aRef.assertID ();
        aEvent.m_sKind = aAcc.m_aRef.kind ().getID ();
        aEvent.m_sExpression = aAcc.m_aRef.expression ();
        aEvent.m_nEvaluations = aAcc.m_nDocEvaluations;
        aEvent.m_nSteps = aAcc.m_nDocSteps;
        aEvent.m_nNanos = aAcc.m_nDocNanos;
        aEvent.m_nAllocatedBytes = aAcc.m_nDocAllocated;
        aEvent.commit ();
      }
      aAcc.resetDocument ();
    }
  }

  @NonNull
  private DocumentProfile _profileDocument (@NonNull final File aXmlFile)
  {
    final IXdmNode aDoc;
    try
    {
      aDoc = new XdmParser ().parse (aXmlFile.toPath ());
    }
    catch (final Exception ex)
    {
      return new DocumentProfile (aXmlFile.getPath (), 0, 0, new CommonsArrayList <> (), "Not parsable: " + ex.getMessage ());
    }

    final XsltEvaluation aEval = m_aExecutable.createEvaluation (new XsltTransformRequest ().setGlobalContextItem (aDoc)
                                                                                         .setResolver (FileResourceResolver.INSTANCE));
    final DynamicContext aBaseCtx = aEval.createDynamicContext ();
    final ICommonsList <String> aFired = new CommonsArrayList <> ();
    final Wrapper <String> aDocError = new Wrapper <> ();
    // nanos, steps
    final long [] aDocCost = new long [2];
    final ICommonsList <IXdmNode> aNodes = _getAllNodes (aDoc);

    switch (m_eStyle)
    {
      case ISO ->
      {
        for (final ICommonsList <CompiledRule> aRules : m_aRulesByPattern)
          for (final IXdmNode aNode : aNodes)
            for (final CompiledRule aRule : aRules)
            {
              if (!aRule.context ().canMatch (aNode))
                continue;
              final DynamicContext aNodeCtx = aBaseCtx.withFocusAndCurrentItem (aNode);
              if (_matches (aRule, aNode, aNodeCtx, aDocCost, aDocError))
              {
                // The first matching rule of the pattern fires, the others are not matched
                _fire (aRule, aNodeCtx, aFired, aDocCost, aDocError);
                break;
              }
            }
      }
      case SCHXSLT2 ->
      {
        final boolean [] aPatternFired = new boolean [m_aRulesByPattern.size ()];
        for (final IXdmNode aNode : aNodes)
        {
          Arrays.fill (aPatternFired, false);
          for (final CompiledRule aRule : m_aAllRules)
          {
            if (!aRule.context ().canMatch (aNode))
              continue;
            final DynamicContext aNodeCtx = aBaseCtx.withFocusAndCurrentItem (aNode);
            if (!_matches (aRule, aNode, aNodeCtx, aDocCost, aDocError))
              continue;
            if (aRule.group ())
              _fire (aRule, aNodeCtx, aFired, aDocCost, aDocError);
            else
              if (!aPatternFired[aRule.patternIndex ()])
              {
                aPatternFired[aRule.patternIndex ()] = true;
                _fire (aRule, aNodeCtx, aFired, aDocCost, aDocError);
              }
            // else: suppressed - the context was evaluated, nothing else
          }
        }
      }
    }

    _emitEvents (aXmlFile);
    aFired.sort (String::compareTo);
    return new DocumentProfile (aXmlFile.getPath (), aDocCost[0], aDocCost[1], aFired, aDocError.get ());
  }

  private static long _median (final long @NonNull [] aValues)
  {
    final long [] aSorted = aValues.clone ();
    Arrays.sort (aSorted);
    return aSorted[aSorted.length / 2];
  }

  /**
   * Profile the Schematron on documents.
   *
   * @param aXmlFiles
   *        The documents. May not be <code>null</code>.
   * @param nWarmupMillis
   *        The minimum duration of the warm-up passes over all documents before the measured
   *        rounds, so that the JIT has compiled the evaluation code and one-off costs (loading a
   *        document with <code>document ()</code>, compiling a regular expression) are not
   *        attributed to the expressions. At least one pass runs if &gt; 0. Must be &ge; 0.
   * @param nMeasuredRounds
   *        The number of measured rounds over all documents, &gt; 0. Times are the median over the
   *        rounds; steps and evaluations must be equal in all rounds.
   * @return The result. Never <code>null</code>.
   */
  @NonNull
  public ProfileResult profile (@NonNull final List <File> aXmlFiles, final long nWarmupMillis, final int nMeasuredRounds)
  {
    ValueEnforcer.notNull (aXmlFiles, "XmlFiles");
    ValueEnforcer.isGE0 (nWarmupMillis, "WarmupMillis");
    ValueEnforcer.isGT0 (nMeasuredRounds, "MeasuredRounds");
    if (m_aExecutable == null)
      _compile ();

    m_bEmitEvents = false;
    if (nWarmupMillis > 0)
    {
      final long nEnd = System.nanoTime () + nWarmupMillis * 1_000_000L;
      do
      {
        for (final File aXmlFile : aXmlFiles)
          _profileDocument (aXmlFile);
      } while (System.nanoTime () < nEnd);
    }
    for (final Accumulator aAcc : m_aAccumulators)
    {
      aAcc.reset ();
      aAcc.m_aRounds.clear ();
    }

    m_bEmitEvents = true;
    ICommonsList <DocumentProfile> aDocuments = null;
    for (int nRound = 0; nRound < nMeasuredRounds; ++nRound)
    {
      aDocuments = new CommonsArrayList <> ();
      for (final File aXmlFile : aXmlFiles)
        aDocuments.add (_profileDocument (aXmlFile));
      for (final Accumulator aAcc : m_aAccumulators)
        aAcc.endRound ();
    }
    m_bEmitEvents = false;

    final ICommonsList <ExpressionProfile> aProfiles = new CommonsArrayList <> ();
    for (final Accumulator aAcc : m_aAccumulators)
    {
      final long [] aLast = aAcc.m_aRounds.getLastOrNull ();
      boolean bDeterministic = true;
      final long [] aNanos = new long [aAcc.m_aRounds.size ()];
      final long [] aAllocated = new long [aAcc.m_aRounds.size ()];
      for (int i = 0; i < aNanos.length; ++i)
      {
        final long [] aRound = aAcc.m_aRounds.get (i);
        if (aRound[0] != aLast[0] || aRound[1] != aLast[1])
          bDeterministic = false;
        aNanos[i] = aRound[2];
        aAllocated[i] = aRound[3];
      }
      aProfiles.add (new ExpressionProfile (aAcc.m_aRef,
                                            aLast[0],
                                            aLast[1],
                                            _median (aNanos),
                                            m_aThreadBean == null ? -1 : _median (aAllocated),
                                            aLast[4],
                                            bDeterministic,
                                            aAcc.m_sError));
    }
    return new ProfileResult (m_eStyle.getAsResultStyle (),
                              nMeasuredRounds,
                              m_bVisitAttributes,
                              m_aThreadBean != null,
                              aProfiles,
                              aDocuments);
  }
}
