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

import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
 * Runs all targets and both profiles on the simple Schematron, in this JVM with tiny iterations:
 * checks the mechanics, the agreement of all pipelines and the mapping of both profiles.
 *
 * @author Philip Helger
 */
public final class HotspotRunnerTest
{
  private static final Logger LOGGER = LoggerFactory.getLogger (HotspotRunnerTest.class);

  @Test
  public void testSimpleAllTargets () throws Exception
  {
    final HotspotRunResult aResult = new HotspotRunner ().run (CSchotspotTestFiles.SIMPLE_SCH,
                                                               CSchotspotTestFiles.getSimpleDocuments (),
                                                               CSchotspotTestFiles.createFastSettings (),
                                                               null);
    for (final String sWarning : new ResultAnalyzer ().getAllWarnings (aResult))
      LOGGER.info ("Warning: " + sWarning);

    final BenchmarkResult aBenchmark = aResult.benchmark ();
    assertNotNull (aBenchmark);
    assertEquals (4, aBenchmark.targets ().size ());
    for (final TargetBenchmarkResult aTarget : aBenchmark.targets ())
    {
      assertTrue (aTarget.target ().getID () + ": " + aTarget.getAllErrorMessages (), aTarget.hasMeasurements ());
      assertTrue (aTarget.getPassStatistics ().median () > 0);
      // Valid document has no results, the invalid one has, the third stops with a runtime error
      assertTrue (aTarget.getDocumentOutputs ().get (0).resultIDs ().isEmpty ());
      assertFalse (aTarget.getDocumentOutputs ().get (1).resultIDs ().isEmpty ());
      assertFalse (aTarget.getDocumentOutputs ().get (2).isSuccess ());
    }
    assertEquals ("" + aBenchmark.getAllOutputDifferences (aResult.getAllDocumentNames ()),
                  0,
                  aBenchmark.getAllOutputDifferences (aResult.getAllDocumentNames ()).size ());

    assertEquals (2, aResult.profiles ().size ());
    assertTrue (aResult.notes ().toString (), aResult.notes ().isEmpty ());
    for (final EDispatchStyle eStyle : EDispatchStyle.values ())
    {
      final ProfileResult aProfile = aResult.getProfile (eStyle.getID ());
      assertNotNull (aProfile);
      // The real pipeline: the third document stops with a runtime error
      assertNull (aProfile.documents ().get (0).errorMessage ());
      assertNull (aProfile.documents ().get (1).errorMessage ());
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
}
