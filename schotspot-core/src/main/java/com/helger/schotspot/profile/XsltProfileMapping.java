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
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsSet;
import com.helger.phoxtrot.xdm.XdmQName;
import com.helger.phoxtrot.xpath.context.StaticContext;
import com.helger.schematron.model.AbstractPSPatternLike;
import com.helger.schematron.model.PSAssertReport;
import com.helger.schematron.model.PSLet;
import com.helger.schematron.model.PSNS;
import com.helger.schematron.model.PSRule;
import com.helger.schematron.model.PSSchema;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.result.model.EExpressionKind;
import com.helger.schotspot.result.model.ExpressionRef;
import com.helger.schotspot.schematron.SchematronModel;

/**
 * Maps the XSLT that ph-schematron generates for a dispatch style back to the Schematron, so that
 * the trace calls of phoxtrot can be booked on the Schematron expressions:
 * <ul>
 * <li>A rule becomes a template rule that contains an <code>svrl:fired-rule</code>. Such a template
 * is identified at run time by its mode and priority, which all styles make unique. It is matched
 * to the rule of the Schematron by its <code>match</code> pattern and the <code>test</code>
 * attributes of its <code>svrl:failed-assert</code> and <code>svrl:successful-report</code>
 * elements (SchXslt: of their child <code>xsl:attribute name="test"</code>), which all styles copy
 * from the Schematron.</li>
 * <li>A rule let becomes an <code>xsl:variable</code> with the value as <code>select</code> within
 * the template.</li>
 * <li>An assert becomes <code>xsl:when test="T"</code> (ISO) respectively <code>xsl:if
 * test="not(T)"</code> (SchXslt in both XSLT versions, SchXslt2, pure-xslt), a report <code>xsl:if
 * test="T"</code> (all).</li>
 * <li>A let of the schema or of a pattern becomes a global <code>xsl:param</code> or
 * <code>xsl:variable</code> of the same name.</li>
 * </ul>
 * Several equal expressions in one rule are told apart by the order of their evaluation, which is
 * the order of the Schematron in all styles. A Schematron expression that is not found gets an error
 * message instead of a cost; a rule template that matches no rule is no rule for the profiler.
 *
 * @author Philip Helger
 */
@NotThreadSafe
final class XsltProfileMapping
{
  /** The XSLT namespace URI */
  static final String XSLT_NS = "http://www.w3.org/1999/XSL/Transform";
  /** The SVRL namespace URI */
  static final String SVRL_NS = "http://purl.oclc.org/dsdl/svrl";
  /** The name of the unnamed mode in Clark notation, as phoxtrot reports it */
  static final String UNNAMED_MODE = "{" + XSLT_NS + "}unnamed";
  /** The message for a Schematron expression without counterpart in the generated XSLT */
  static final String NOT_IN_XSLT = "Not in the XSLT generated for this style (e.g. not in the active phase, or not supported by the style)";

  /**
   * The key of a template rule at run time.
   *
   * @param mode
   *        The mode in Clark notation. Never <code>null</code>.
   * @param priority
   *        The priority.
   */
  record TemplateKey (@NonNull String mode, double priority)
  {}

  /**
   * The Schematron expressions of one rule template, by the key of their XSLT expression
   * ({@link #getExpressionKey(String, String)}). Equal keys are kept in their order.
   */
  static final class RuleEntry
  {
    private final ProfileAccumulator m_aContextAcc;
    private final ICommonsMap <String, Integer> m_aKeyIndex = new CommonsHashMap <> ();
    private final ICommonsList <ICommonsList <ProfileAccumulator>> m_aAccs = new CommonsArrayList <> ();

    RuleEntry (@NonNull final ProfileAccumulator aContextAcc)
    {
      m_aContextAcc = aContextAcc;
    }

    void add (@NonNull final String sKey, @NonNull final ProfileAccumulator aAcc)
    {
      final Integer aIndex = m_aKeyIndex.get (sKey);
      if (aIndex == null)
      {
        m_aKeyIndex.put (sKey, Integer.valueOf (m_aAccs.size ()));
        m_aAccs.add (new CommonsArrayList <> (aAcc));
      }
      else
        m_aAccs.get (aIndex.intValue ()).add (aAcc);
    }

    @NonNull
    ProfileAccumulator getContextAcc ()
    {
      return m_aContextAcc;
    }

    int getKeyCount ()
    {
      return m_aAccs.size ();
    }

    /**
     * @return The index of the key, or -1 if the key is no Schematron expression of this rule.
     */
    int getKeyIndex (@NonNull final String sKey)
    {
      final Integer aIndex = m_aKeyIndex.get (sKey);
      return aIndex == null ? -1 : aIndex.intValue ();
    }

    /**
     * @return The accumulator of the n-th evaluation of the key within one invocation of the
     *         template.
     */
    @NonNull
    ProfileAccumulator getAcc (final int nKeyIndex, final int nOccurrence)
    {
      final ICommonsList <ProfileAccumulator> aList = m_aAccs.get (nKeyIndex);
      return aList.get (Math.min (nOccurrence, aList.size () - 1));
    }
  }

  /** An expression attribute of an XSLT element: location such as <code>xsl:if/@test</code> and value */
  private record Candidate (@NonNull String location, @NonNull String source)
  {}

  /** A rule template of the generated XSLT */
  private record XsltRule (@NonNull String match,
                           @Nullable TemplateKey key,
                           @NonNull ICommonsList <String> tests,
                           @NonNull ICommonsList <Candidate> candidates)
  {}

  /**
   * An expected XSLT expression of a Schematron expression: location and source. For a test the
   * source is <code>prefix + test + suffix</code>, with the test text taken from the generated XSLT.
   *
   * @param testIndex
   *        The 0-based index of the test within the rule, -1 for a let.
   */
  private record Expected (@NonNull String location,
                           @NonNull String prefix,
                           @NonNull String source,
                           @NonNull String suffix,
                           int testIndex,
                           @NonNull ProfileAccumulator acc)
  {}

  /** A rule of the Schematron with its accumulators */
  private record SchRule (@NonNull String context,
                          @NonNull ICommonsList <String> tests,
                          @NonNull ProfileAccumulator contextAcc,
                          @NonNull ICommonsList <ProfileAccumulator> allAccs,
                          @NonNull ICommonsList <Expected> expected)
  {}

  private final ICommonsList <ProfileAccumulator> m_aSchematronAccs = new CommonsArrayList <> ();
  private final ICommonsMap <TemplateKey, RuleEntry> m_aRules = new CommonsHashMap <> ();
  private final ICommonsMap <String, ProfileAccumulator> m_aGlobalLets = new CommonsHashMap <> ();
  private final ICommonsList <String> m_aNotes = new CommonsArrayList <> ();

  /**
   * Constructor
   *
   * @param aXslt
   *        The XSLT generated by ph-schematron. May not be <code>null</code>.
   * @param aModel
   *        The Schematron. May not be <code>null</code>.
   * @param eStyle
   *        The dispatch style the XSLT was generated for. May not be <code>null</code>.
   */
  XsltProfileMapping (@NonNull final Document aXslt,
                      @NonNull final SchematronModel aModel,
                      @NonNull final EDispatchStyle eStyle)
  {
    ValueEnforcer.notNull (aXslt, "Xslt");
    ValueEnforcer.notNull (aModel, "Model");
    ValueEnforcer.notNull (eStyle, "Style");

    final ICommonsSet <String> aGlobalNames = new CommonsHashSet <> ();
    final ICommonsList <XsltRule> aXsltRules = new CommonsArrayList <> ();
    _readXslt (aXslt, aGlobalNames, aXsltRules);

    final ICommonsList <SchRule> aSchRules = _createAccumulators (aModel.getPreprocessedSchema (), eStyle, aGlobalNames);
    _matchRules (aXsltRules, aSchRules);
  }

  /**
   * The form of an expression for comparisons: without any whitespace, because the styles copy the
   * text with or without leading and trailing whitespace and with line breaks. Only expressions of
   * one rule are compared, so this cannot mix up different expressions in practice.
   */
  @NonNull
  private static String _normalise (@NonNull final String s)
  {
    return s.replaceAll ("\\s+", "");
  }

  @NonNull
  private static String _getAttr (@NonNull final Element aElement, @NonNull final String sName)
  {
    return aElement.getAttribute (sName);
  }

  private static boolean _isXslt (@NonNull final Node aNode, @NonNull final String sLocalName)
  {
    return aNode instanceof Element && XSLT_NS.equals (aNode.getNamespaceURI ()) && sLocalName.equals (aNode.getLocalName ());
  }

  /**
   * The attributes of a literal result element are attribute value templates: a literal curly
   * bracket is written twice (SchXslt2 escapes the test text this way).
   */
  @NonNull
  private static String _getAvtLiteral (@NonNull final String sAvt)
  {
    return sAvt.replace ("{{", "{").replace ("}}", "}");
  }

  /**
   * @return The test text of an <code>svrl:failed-assert</code> or
   *         <code>svrl:successful-report</code>: the <code>test</code> attribute (ISO, SchXslt2) or
   *         the content of a child <code>xsl:attribute name="test"</code> (SchXslt).
   */
  @NonNull
  private static String _getSvrlTest (@NonNull final Element aSvrlElement)
  {
    if (aSvrlElement.hasAttribute ("test"))
      return _getAvtLiteral (_getAttr (aSvrlElement, "test"));
    for (Node aChild = aSvrlElement.getFirstChild (); aChild != null; aChild = aChild.getNextSibling ())
      if (_isXslt (aChild, "attribute") && "test".equals (_getAttr ((Element) aChild, "name").trim ()))
        return aChild.getTextContent ();
    return "";
  }

  /**
   * Resolve a lexical name of the XSLT (<code>local</code>, <code>prefix:local</code>,
   * <code>Q{uri}local</code>) to Clark notation.
   */
  @NonNull
  private static String _getClarkName (@NonNull final Element aContext, @NonNull final String sLexical)
  {
    final String sName = sLexical.trim ();
    if (sName.startsWith ("Q{"))
    {
      final int nEnd = sName.indexOf ('}');
      if (nEnd > 0)
      {
        final String sUri = sName.substring (2, nEnd);
        final String sLocal = sName.substring (nEnd + 1);
        return sUri.isEmpty () ? sLocal : "{" + sUri + "}" + sLocal;
      }
      return sName;
    }
    final int nColon = sName.indexOf (':');
    if (nColon > 0)
    {
      final String sUri = aContext.lookupNamespaceURI (sName.substring (0, nColon));
      if (StringHelper.isNotEmpty (sUri))
        return "{" + sUri + "}" + sName.substring (nColon + 1);
    }
    return sName;
  }

  /**
   * Collect the test attributes of the SVRL results and the expression attributes of the XSLT
   * elements below a template.
   *
   * @return <code>true</code> if an <code>svrl:fired-rule</code> was found.
   */
  private static boolean _collectRecursive (@NonNull final Node aNode,
                                            @NonNull final ICommonsList <String> aTests,
                                            @NonNull final ICommonsList <Candidate> aCandidates)
  {
    boolean ret = false;
    for (Node aChild = aNode.getFirstChild (); aChild != null; aChild = aChild.getNextSibling ())
      if (aChild instanceof final Element aElement)
      {
        final String sNS = aElement.getNamespaceURI ();
        final String sLocalName = aElement.getLocalName ();
        if (SVRL_NS.equals (sNS))
        {
          if ("fired-rule".equals (sLocalName))
            ret = true;
          else
            if ("failed-assert".equals (sLocalName) || "successful-report".equals (sLocalName))
              aTests.add (_getSvrlTest (aElement));
        }
        else
          if (XSLT_NS.equals (sNS))
          {
            if (aElement.hasAttribute ("test"))
              aCandidates.add (new Candidate ("xsl:" + sLocalName + "/@test", _getAttr (aElement, "test")));
            if (aElement.hasAttribute ("select"))
              aCandidates.add (new Candidate ("xsl:" + sLocalName + "/@select", _getAttr (aElement, "select")));
          }
        if (_collectRecursive (aElement, aTests, aCandidates))
          ret = true;
      }
    return ret;
  }

  /**
   * @return The template key, or <code>null</code> if mode or priority cannot be determined.
   */
  @Nullable
  private static TemplateKey _getTemplateKey (@NonNull final Element aTemplate)
  {
    final String sMode = _getAttr (aTemplate, "mode").trim ();
    if (sMode.contains (" ") || sMode.startsWith ("#"))
      return null;
    final String sPriority = _getAttr (aTemplate, "priority").trim ();
    if (sPriority.isEmpty ())
      return null;
    try
    {
      return new TemplateKey (sMode.isEmpty () ? UNNAMED_MODE : _getClarkName (aTemplate, sMode),
                              Double.parseDouble (sPriority));
    }
    catch (final NumberFormatException ex)
    {
      return null;
    }
  }

  private static void _readXslt (@NonNull final Document aXslt,
                                 @NonNull final ICommonsSet <String> aGlobalNames,
                                 @NonNull final ICommonsList <XsltRule> aXsltRules)
  {
    final Element aRoot = aXslt.getDocumentElement ();
    for (Node aChild = aRoot.getFirstChild (); aChild != null; aChild = aChild.getNextSibling ())
    {
      if ((_isXslt (aChild, "param") || _isXslt (aChild, "variable")) && ((Element) aChild).hasAttribute ("name"))
        aGlobalNames.add (_getClarkName ((Element) aChild, _getAttr ((Element) aChild, "name")));

      if (_isXslt (aChild, "template") && ((Element) aChild).hasAttribute ("match"))
      {
        final Element aTemplate = (Element) aChild;
        final ICommonsList <String> aTests = new CommonsArrayList <> ();
        final ICommonsList <Candidate> aCandidates = new CommonsArrayList <> ();
        final boolean bFiredRule = _collectRecursive (aTemplate, aTests, aCandidates);
        if (bFiredRule)
          aXsltRules.add (new XsltRule (_getAttr (aTemplate, "match"), _getTemplateKey (aTemplate), aTests, aCandidates));
      }
    }
  }

  @NonNull
  private ProfileAccumulator _createAcc (@NonNull final ExpressionRef aRef)
  {
    final ProfileAccumulator ret = new ProfileAccumulator (aRef);
    m_aSchematronAccs.add (ret);
    return ret;
  }

  private void _addGlobalLets (@NonNull final Iterable <PSLet> aLets,
                               @Nullable final String sPatternID,
                               @NonNull final StaticContext aSC,
                               @NonNull final ICommonsSet <String> aGlobalNames)
  {
    int nIndex = 0;
    for (final PSLet aLet : aLets)
    {
      nIndex++;
      final ProfileAccumulator aAcc = _createAcc (ExpressionRef.createGlobalLet (StringHelper.getNotNull (aLet.getValue (),
                                                                                                         ""),
                                                                                 sPatternID,
                                                                                 nIndex));
      String sClark;
      try
      {
        sClark = aSC.resolveQName (aLet.getName ()).getClarkName ();
      }
      catch (final RuntimeException ex)
      {
        aAcc.setError ("The name '" + aLet.getName () + "' cannot be resolved: " + ex.getMessage ());
        continue;
      }
      if (!aGlobalNames.contains (sClark))
        aAcc.setError (NOT_IN_XSLT);
      else
        m_aGlobalLets.putIfAbsent (sClark, aAcc);
    }
  }

  @NonNull
  private ICommonsList <SchRule> _createAccumulators (@NonNull final PSSchema aSchema,
                                                      @NonNull final EDispatchStyle eStyle,
                                                      @NonNull final ICommonsSet <String> aGlobalNames)
  {
    final StaticContext aSC = new StaticContext ();
    for (final PSNS aNS : aSchema.getAllNSs ())
      aSC.declareNamespace (aNS.getPrefix (), aNS.getUri ());
    _addGlobalLets (aSchema.getAllLets (), null, aSC, aGlobalNames);

    final ICommonsList <AbstractPSPatternLike> aPatterns = new CommonsArrayList <> ();
    aPatterns.addAll (aSchema.getAllPatterns ());
    aPatterns.addAll (aSchema.getAllGroups ());
    aPatterns.removeIf (AbstractPSPatternLike::isAbstract);

    final ICommonsList <SchRule> ret = new CommonsArrayList <> ();
    int nPatternIndex = 0;
    for (final AbstractPSPatternLike aPattern : aPatterns)
    {
      nPatternIndex++;
      final String sPatternID = StringHelper.isNotEmpty (aPattern.getID ()) ? aPattern.getID () : "#" + nPatternIndex;
      _addGlobalLets (aPattern.getAllLets (), sPatternID, aSC, aGlobalNames);

      int nRuleIndex = 0;
      for (final PSRule aRule : aPattern.getAllRules ())
      {
        nRuleIndex++;
        final String sContext = aRule.getContext ();
        if (aRule.isAbstract () || StringHelper.isEmpty (sContext))
          continue;
        final String sRuleID = StringHelper.isNotEmpty (aRule.getID ()) ? aRule.getID () : "#" + nRuleIndex;
        final ICommonsList <ProfileAccumulator> aAllAccs = new CommonsArrayList <> ();
        final ICommonsList <Expected> aExpected = new CommonsArrayList <> ();
        final ProfileAccumulator aContextAcc = _createAcc (ExpressionRef.createInRule (EExpressionKind.RULE_CONTEXT,
                                                                                       sContext,
                                                                                       sPatternID,
                                                                                       sRuleID,
                                                                                       0,
                                                                                       null));
        aAllAccs.add (aContextAcc);

        int nLetIndex = 0;
        for (final PSLet aLet : aRule.getAllLets ())
        {
          nLetIndex++;
          final String sValue = StringHelper.getNotNull (aLet.getValue (), "");
          final ProfileAccumulator aAcc = _createAcc (ExpressionRef.createInRule (EExpressionKind.LET_VALUE,
                                                                                  sValue,
                                                                                  sPatternID,
                                                                                  sRuleID,
                                                                                  nLetIndex,
                                                                                  null));
          aAllAccs.add (aAcc);
          if (sValue.isEmpty ())
            aAcc.setError ("A let with element content has no expression; its cost counts with the expression that first reads it");
          else
            aExpected.add (new Expected ("xsl:variable/@select", "", sValue, "", -1, aAcc));
        }

        final ICommonsList <String> aTests = new CommonsArrayList <> ();
        int nTestIndex = 0;
        for (final PSAssertReport aAR : aRule.getAllAssertReports ())
        {
          nTestIndex++;
          final String sTest = StringHelper.getNotNull (aAR.getTest (), "");
          aTests.add (sTest);
          final ProfileAccumulator aAcc = _createAcc (ExpressionRef.createInRule (EExpressionKind.TEST,
                                                                                  sTest,
                                                                                  sPatternID,
                                                                                  sRuleID,
                                                                                  nTestIndex,
                                                                                  StringHelper.isNotEmpty (aAR.getID ()) ? aAR.getID ()
                                                                                                                         : null));
          aAllAccs.add (aAcc);
          final int nIndex = nTestIndex - 1;
          if (aAR.isReport ())
            aExpected.add (new Expected ("xsl:if/@test", "", sTest, "", nIndex, aAcc));
          else
            switch (eStyle)
            {
              case ISO -> aExpected.add (new Expected ("xsl:when/@test", "", sTest, "", nIndex, aAcc));
              case SCHXSLT1_XSLT1, SCHXSLT1, SCHXSLT2, PURE_XSLT -> aExpected.add (new Expected ("xsl:if/@test",
                                                                                      "not(",
                                                                                      sTest,
                                                                                      ")",
                                                                                      nIndex,
                                                                                      aAcc));
            }
        }
        ret.add (new SchRule (sContext, aTests, aContextAcc, aAllAccs, aExpected));
      }
    }
    return ret;
  }

  /**
   * @return The number of tests that the rule template and the rule have in common, or -1 if their
   *         contexts or their numbers of tests differ.
   */
  private static int _getAgreement (@NonNull final XsltRule aXsltRule, @NonNull final SchRule aSchRule)
  {
    if (!_normalise (aXsltRule.match ()).equals (_normalise (aSchRule.context ())))
      return -1;
    if (aXsltRule.tests ().size () != aSchRule.tests ().size ())
      return -1;
    int ret = 0;
    for (int i = 0; i < aXsltRule.tests ().size (); ++i)
      if (_normalise (aXsltRule.tests ().get (i)).equals (_normalise (aSchRule.tests ().get (i))))
        ret++;
    return ret;
  }

  /**
   * Map the expressions of a rule to those of its template. Tests are taken by position from the
   * generated XSLT, which may differ from the preprocessed Schematron (e.g. an abstract pattern
   * parameter defined twice).
   */
  @NonNull
  private RuleEntry _createRuleEntry (@NonNull final XsltRule aXsltRule, @NonNull final SchRule aSchRule)
  {
    final RuleEntry ret = new RuleEntry (aSchRule.contextAcc ());
    final boolean [] aUsed = new boolean [aXsltRule.candidates ().size ()];
    for (final Expected aExpected : aSchRule.expected ())
    {
      String sText = aExpected.source ();
      if (aExpected.testIndex () >= 0)
      {
        final String sXsltText = aXsltRule.tests ().get (aExpected.testIndex ());
        if (!_normalise (sXsltText).equals (_normalise (sText)))
          m_aNotes.add ("The generated XSLT tests '" +
                        sXsltText +
                        "' where the preprocessed Schematron has '" +
                        sText +
                        "' (" +
                        aExpected.acc ().getRef ().getDisplayLocation () +
                        "); the cost is that of the generated XSLT");
        sText = sXsltText;
      }
      final String sSource = _normalise (aExpected.prefix () + sText + aExpected.suffix ());
      boolean bFound = false;
      for (int i = 0; i < aUsed.length; ++i)
      {
        final Candidate aCandidate = aXsltRule.candidates ().get (i);
        if (!aUsed[i] && aCandidate.location ().equals (aExpected.location ()) && _normalise (aCandidate.source ()).equals (sSource))
        {
          aUsed[i] = true;
          ret.add (getExpressionKey (aCandidate.location (), aCandidate.source ()), aExpected.acc ());
          bFound = true;
          break;
        }
      }
      if (!bFound)
        aExpected.acc ().setError (NOT_IN_XSLT);
    }
    return ret;
  }

  private void _matchRules (@NonNull final ICommonsList <XsltRule> aXsltRules, @NonNull final ICommonsList <SchRule> aSchRules)
  {
    final boolean [] aUsed = new boolean [aSchRules.size ()];
    int nNext = 0;
    for (final XsltRule aXsltRule : aXsltRules)
    {
      // All styles keep the order of the Schematron, so the next unused rule is preferred. If no
      // rule agrees in all tests, the one that agrees in most (at least half) is taken
      final int nTests = aXsltRule.tests ().size ();
      int nFound = -1;
      int nBest = -1;
      for (int k = 0; k < aSchRules.size () && nBest < nTests; ++k)
      {
        final int i = (nNext + k) % aSchRules.size ();
        if (!aUsed[i])
        {
          final int nAgreement = _getAgreement (aXsltRule, aSchRules.get (i));
          if (nAgreement > nBest && nAgreement * 2 >= nTests)
          {
            nBest = nAgreement;
            nFound = i;
          }
        }
      }

      if (nFound < 0)
      {
        m_aNotes.add ("The rule template for '" + aXsltRule.match () + "' of the generated XSLT matches no rule of the Schematron; its cost counts as pipeline");
        continue;
      }
      if (aXsltRule.key () == null)
      {
        m_aNotes.add ("The rule template for '" + aXsltRule.match () + "' of the generated XSLT has no unique mode and priority; its cost counts as pipeline");
        continue;
      }
      aUsed[nFound] = true;
      nNext = nFound + 1;
      m_aRules.put (aXsltRule.key (), _createRuleEntry (aXsltRule, aSchRules.get (nFound)));
    }

    for (int i = 0; i < aUsed.length; ++i)
      if (!aUsed[i])
        for (final ProfileAccumulator aAcc : aSchRules.get (i).allAccs ())
          aAcc.setError (NOT_IN_XSLT);
  }

  /**
   * @param sXsltLocation
   *        The location, e.g. <code>xsl:when/@test</code>. May not be <code>null</code>.
   * @param sSource
   *        The source text of the expression. May not be <code>null</code>.
   * @return The key of an expression of the generated XSLT. Never <code>null</code>.
   */
  @NonNull
  static String getExpressionKey (@NonNull final String sXsltLocation, @NonNull final String sSource)
  {
    return sXsltLocation + "|" + sSource;
  }

  /**
   * @param aName
   *        A name. May not be <code>null</code>.
   * @return The name as shown in an XSLT location: <code>xsl:</code> or <code>svrl:</code> plus the
   *         local name in these namespaces, else the EQName. Never <code>null</code>.
   */
  @NonNull
  static String getDisplayName (@NonNull final XdmQName aName)
  {
    if (XSLT_NS.equals (aName.namespaceUri ()))
      return "xsl:" + aName.localName ();
    if (SVRL_NS.equals (aName.namespaceUri ()))
      return "svrl:" + aName.localName ();
    return aName.getEQName ();
  }

  /**
   * @return The accumulators of the Schematron expressions in document order. Never
   *         <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  ICommonsList <ProfileAccumulator> getAllSchematronAccs ()
  {
    return m_aSchematronAccs.getClone ();
  }

  /**
   * @return The rule of a template rule, or <code>null</code> if it is no rule template.
   */
  @Nullable
  RuleEntry getRule (@NonNull final TemplateKey aKey)
  {
    return m_aRules.get (aKey);
  }

  /**
   * @return The accumulator of a global variable in Clark notation, or <code>null</code> if it is no
   *         let of the Schematron.
   */
  @Nullable
  ProfileAccumulator getGlobalLet (@NonNull final String sClarkName)
  {
    return m_aGlobalLets.get (sClarkName);
  }

  /**
   * @return Problems of the mapping that concern the generated XSLT. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  ICommonsList <String> getAllNotes ()
  {
    return m_aNotes.getClone ();
  }
}
