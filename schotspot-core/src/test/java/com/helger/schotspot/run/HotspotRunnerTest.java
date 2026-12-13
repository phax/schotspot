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
package com.helger.schotspot.run;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.schotspot.CSchotspotTestFiles;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.result.analysis.ResultAnalyzer;
import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.model.BenchmarkResult;
import com.helger.schotspot.result.model.EExpressionKind;
import com.helger.schotspot.result.model.ExpressionProfile;
import com.helger.schotspot.result.model.HotspotRunResult;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.result.model.TargetBenchmarkResult;

/**
 * Runs the targets and profiles of all dispatch styles on the simple Schematron, in this JVM with
 * tiny iterations: checks the mechanics, the agreement of all pipelines and the mapping of the
 * profiles.
 *
 * @author Philip Helger
 */
public final class HotspotRunnerTest
{
  private static final Logger LOGGER = LoggerFactory.getLogger (HotspotRunnerTest.class);

  private static void _assertProfile (@NonNull final EDispatchStyle eStyle,
                                      @Nullable final ProfileResult aProfile,
                                      final boolean bWithErrorDocument)
  {
    assertNotNull (eStyle.getID (), aProfile);
    // The real pipeline: the third document stops with a runtime error
    assertNull (aProfile.documents ().get (0).errorMessage ());
    assertNull (aProfile.documents ().get (1).errorMessage ());
    if (bWithErrorDocument)
      assertNotNull (aProfile.documents ().get (2).errorMessage ());
    // Every Schematron expression is found in the generated XSLT
    for (final ExpressionProfile aExpr : aProfile.expressions ())
      if (aExpr.ref ().kind ().isSchematron ())
        assertNull (eStyle + ": " + aExpr.ref ().getKey (), aExpr.errorMessage ());
    // The rule context of the first rule matches once per document (on two documents)
    final ExpressionProfile aOrders = aProfile.expressions ().findFirst (x -> x.ref ().getKey ().equals ("order/#1/rule-context"));
    assertTrue (eStyle + ": " + aOrders, aOrders.matchCount () >= 2);
    // The let and the global let are evaluated, the tests are
    for (final String sKey : new String [] { "order/#2/let-value#1", "schema/global-let-value#1", "order/#2/test#1", "line/#1/test#2" })
      assertTrue (eStyle + ": " + sKey, aProfile.expressions ().findFirst (x -> x.ref ().getKey ().equals (sKey)).evaluations () > 0);
    // The work of the generated XSLT is measured separately
    assertTrue (aProfile.getSchematronSteps () < aProfile.getTotalSteps ());
  }

  private static void _assertBenchmark (@NonNull final HotspotRunResult aResult,
                                        final int nTargets,
                                        final boolean bWithErrorDocument)
  {
    final BenchmarkResult aBenchmark = aResult.benchmark ();
    assertNotNull (aBenchmark);
    assertEquals (nTargets, aBenchmark.targets ().size ());
    for (final TargetBenchmarkResult aTarget : aBenchmark.targets ())
    {
      assertTrue (aTarget.target ().getID () + ": " + aTarget.getAllErrorMessages (), aTarget.hasMeasurements ());
      assertTrue (aTarget.getPassStatistics ().median () > 0);
      // Valid document has no results, the invalid one has, the third stops with a runtime error
      assertTrue (aTarget.getDocumentOutputs ().get (0).resultIDs ().isEmpty ());
      assertFalse (aTarget.getDocumentOutputs ().get (1).resultIDs ().isEmpty ());
      if (bWithErrorDocument)
        assertFalse (aTarget.getDocumentOutputs ().get (2).isSuccess ());
    }
    assertEquals ("" + aBenchmark.getAllOutputDifferences (aResult.getAllDocumentNames ()),
                  0,
                  aBenchmark.getAllOutputDifferences (aResult.getAllDocumentNames ()).size ());
  }

  @Test
  public void testSimpleAllTargets () throws Exception
  {
    final HotspotRunResult aResult = new HotspotRunner ().run (CSchotspotTestFiles.SIMPLE_SCH,
                                                               CSchotspotTestFiles.getSimpleDocuments (),
                                                               CSchotspotTestFiles.createFastSettings (),
                                                               null);
    for (final String sWarning : new ResultAnalyzer ().getAllWarnings (aResult))
      LOGGER.info ("Warning: " + sWarning);

    // The default styles: ISO and SchXslt2, each on both processors
    _assertBenchmark (aResult, 4, true);

    assertEquals (2, aResult.profiles ().size ());
    assertTrue (aResult.notes ().toString (), aResult.notes ().isEmpty ());
    for (final EDispatchStyle eStyle : EDispatchStyle.getAllDefault ())
      _assertProfile (eStyle, aResult.getProfile (eStyle.getID ()), true);

    // SchXslt2 matches the second rule of pattern "line" on every line (suppressed), ISO does not
    final ProfileResult aIso = aResult.getProfile (EDispatchStyle.ISO.getID ());
    final ProfileResult aSchXslt2 = aResult.getProfile (EDispatchStyle.SCHXSLT2.getID ());
    final ExpressionProfile aIsoRule2 = aIso.expressions ()
                                            .findFirst (x -> x.ref ().getKey ().equals ("line/#2/rule-context"));
    final ExpressionProfile aSchXslt2Rule2 = aSchXslt2.expressions ()
                                                      .findFirst (x -> x.ref ().getKey ().equals ("line/#2/rule-context"));
    assertNotNull (aIsoRule2);
    assertNotNull (aSchXslt2Rule2);
    assertEquals (EExpressionKind.RULE_CONTEXT, aIsoRule2.ref ().kind ());
    assertTrue (aSchXslt2Rule2.evaluations () > aIsoRule2.evaluations ());

    // JSON round trip keeps the raw data and therefore all statistics
    final HotspotRunResult aRead = HotspotResultJson.read (HotspotResultJson.getAsJson (aResult));
    assertEquals (HotspotResultJson.getAsString (aResult), HotspotResultJson.getAsString (aRead));
  }

  @Test
  public void testSchXsltXslt2 () throws Exception
  {
    final HotspotSettings aSettings = CSchotspotTestFiles.createFastSettings ();
    aSettings.setStyles (new CommonsArrayList <> (EDispatchStyle.ISO, EDispatchStyle.SCHXSLT1));
    final HotspotRunResult aResult = new HotspotRunner ().run (CSchotspotTestFiles.SIMPLE_SCH,
                                                               CSchotspotTestFiles.getSimpleDocuments (),
                                                               aSettings,
                                                               null);
    _assertBenchmark (aResult, 4, true);
    assertEquals (2, aResult.profiles ().size ());
    assertTrue (aResult.notes ().toString (), aResult.notes ().isEmpty ());
    _assertProfile (EDispatchStyle.SCHXSLT1, aResult.getProfile (EDispatchStyle.SCHXSLT1.getID ()), true);

    // Like SchXslt2, SchXslt matches the second rule of pattern "line" on every line (suppressed)
    final ExpressionProfile aIsoRule2 = aResult.getProfile (EDispatchStyle.ISO.getID ())
                                               .expressions ()
                                               .findFirst (x -> x.ref ().getKey ().equals ("line/#2/rule-context"));
    final ExpressionProfile aSchXsltRule2 = aResult.getProfile (EDispatchStyle.SCHXSLT1.getID ())
                                                   .expressions ()
                                                   .findFirst (x -> x.ref ().getKey ().equals ("line/#2/rule-context"));
    assertTrue (aSchXsltRule2.evaluations () > aIsoRule2.evaluations ());
  }

  @Test
  public void testSchXsltXslt1 () throws Exception
  {
    final HotspotSettings aSettings = CSchotspotTestFiles.createFastSettings ();
    aSettings.setStyles (new CommonsArrayList <> (EDispatchStyle.SCHXSLT1_XSLT1));
    // XPath 1.0 raises no error on the third document
    final HotspotRunResult aResult = new HotspotRunner ().run (CSchotspotTestFiles.SIMPLE_XSLT1_SCH,
                                                               new CommonsArrayList <> (CSchotspotTestFiles.SIMPLE_VALID,
                                                                                        CSchotspotTestFiles.SIMPLE_INVALID),
                                                               aSettings,
                                                               null);
    _assertBenchmark (aResult, 2, false);
    assertEquals (1, aResult.profiles ().size ());
    assertTrue (aResult.notes ().toString (), aResult.notes ().isEmpty ());
    _assertProfile (EDispatchStyle.SCHXSLT1_XSLT1, aResult.getProfile (EDispatchStyle.SCHXSLT1_XSLT1.getID ()), false);
  }

  @Test
  public void testPureXslt () throws Exception
  {
    final HotspotSettings aSettings = CSchotspotTestFiles.createFastSettings ();
    aSettings.setStyles (new CommonsArrayList <> (EDispatchStyle.ISO, EDispatchStyle.PURE_XSLT));
    final HotspotRunResult aResult = new HotspotRunner ().run (CSchotspotTestFiles.SIMPLE_SCH,
                                                               CSchotspotTestFiles.getSimpleDocuments (),
                                                               aSettings,
                                                               null);
    _assertBenchmark (aResult, 4, true);
    assertEquals (2, aResult.profiles ().size ());
    assertTrue (aResult.notes ().toString (), aResult.notes ().isEmpty ());
    _assertProfile (EDispatchStyle.PURE_XSLT, aResult.getProfile (EDispatchStyle.PURE_XSLT.getID ()), true);
  }
}
