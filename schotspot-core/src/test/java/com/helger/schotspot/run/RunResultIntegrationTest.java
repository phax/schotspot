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
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.schotspot.CSchotspotTestFiles;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.result.compare.EChangeVerdict;
import com.helger.schotspot.result.compare.RunComparator;
import com.helger.schotspot.result.compare.RunComparison;
import com.helger.schotspot.result.json.RunComparisonJson;
import com.helger.schotspot.result.markdown.HotspotMarkdownWriter;
import com.helger.schotspot.result.markdown.RunComparisonMarkdownWriter;
import com.helger.schotspot.result.model.HotspotRunResult;

/**
 * Runs the simple Schematron and checks the result library on real data: comparison with itself,
 * Markdown and JSON of the comparison, the report.
 *
 * @author Philip Helger
 */
public final class RunResultIntegrationTest
{
  @Test
  public void testCompareWithItself () throws Exception
  {
    final HotspotSettings aSettings = CSchotspotTestFiles.createFastSettings ();
    final HotspotRunResult aResult = new HotspotRunner ().run (CSchotspotTestFiles.SIMPLE_SCH,
                                                               CSchotspotTestFiles.getSimpleDocuments (),
                                                               aSettings,
                                                               null);
    final RunComparison aComparison = RunComparator.compare (aResult, aResult);
    assertTrue (aComparison.comparabilityNotes ().toString (), aComparison.comparabilityNotes ().isEmpty ());
    assertFalse (aComparison.hasRegression ());
    assertEquals (4, aComparison.targets ().size ());
    for (final RunComparison.TargetDelta aDelta : aComparison.targets ())
      assertEquals (EChangeVerdict.NO_SIGNIFICANT_CHANGE, aDelta.verdict ());
    assertTrue (aComparison.outputChanges ().isEmpty ());
    assertEquals (2, aComparison.profiles ().size ());
    for (final RunComparison.ProfileDelta aProfile : aComparison.profiles ())
      assertTrue (aProfile.changedExpressions ().isEmpty ());

    // The writers must not fail
    assertTrue (RunComparisonMarkdownWriter.getAsMarkdown (aComparison).contains ("no-significant-change"));
    assertTrue (RunComparisonJson.getAsJson (aComparison).containsKey ("targets"));
    final String sReport = HotspotMarkdownWriter.getAsMarkdown (aResult);
    assertTrue (sReport.contains ("## End-to-end performance"));
    assertTrue (sReport.contains ("## Hotspots - SchXslt2"));
  }

  @Test
  public void testOnlyOneStyleAndProcessor () throws Exception
  {
    final HotspotSettings aSettings = CSchotspotTestFiles.createFastSettings ();
    aSettings.setStyles (new CommonsArrayList <> (EDispatchStyle.SCHXSLT2));
    aSettings.setProcessors (new CommonsArrayList <> (EXsltProcessor.PHOXTROT));
    final HotspotRunResult aResult = new HotspotRunner ().run (CSchotspotTestFiles.SIMPLE_SCH,
                                                               CSchotspotTestFiles.getSimpleDocuments (),
                                                               aSettings,
                                                               null);
    assertEquals (1, aResult.benchmark ().targets ().size ());
    assertEquals (1, aResult.profiles ().size ());
    // The fidelity check uses the measured phoxtrot pipeline of the same style
    assertEquals ("schxslt2:phoxtrot", aResult.fidelity ().getFirstOrNull ().referenceTargetID ());
    assertTrue (aResult.fidelity ().getFirstOrNull ().isFaithful ());
  }
}
