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
package com.helger.schotspot.result.analysis;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.result.CSchotspotResultTestFiles;
import com.helger.schotspot.result.model.HotspotRunResult;

/**
 * Test class for {@link ResultAnalyzer}.
 *
 * @author Philip Helger
 */
public final class ResultAnalyzerTest
{
  @Test
  public void testThresholds ()
  {
    final HotspotRunResult aResult = CSchotspotResultTestFiles.readSimpleQuick ();
    final ICommonsList <String> aDefault = new ResultAnalyzer ().getAllWarnings (aResult);
    assertTrue (aDefault.containsAny (x -> x.startsWith ("Quick mode")));

    // Generous thresholds give fewer warnings, the setting based ones remain
    final ICommonsList <String> aGenerous = new ResultAnalyzer ().setMaxCiHalfWidth (10)
                                                                 .setMaxForkSpread (10)
                                                                 .setMaxMeasurementDrift (10)
                                                                 .setMaxGcShare (1)
                                                                 .getAllWarnings (aResult);
    assertTrue (aGenerous.size () <= aDefault.size ());
    assertTrue (aGenerous.containsAny (x -> x.startsWith ("Quick mode")));
    assertTrue (aGenerous.containsNone (x -> x.contains ("confidence interval is")));
    assertTrue (aGenerous.containsNone (x -> x.contains ("the forks differ")));
  }
}
