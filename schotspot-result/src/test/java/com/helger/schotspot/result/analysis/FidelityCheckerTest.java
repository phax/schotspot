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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.result.model.DocumentProfile;
import com.helger.schotspot.result.model.FidelityResult;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.result.model.ResultStyle;
import com.helger.schotspot.result.model.SvrlSummary;

/**
 * Test class for {@link FidelityChecker}.
 *
 * @author Philip Helger
 */
public final class FidelityCheckerTest
{
  private static final ResultStyle STYLE = new ResultStyle ("iso", "ISO skeleton");
  private static final ICommonsList <String> NAMES = new CommonsArrayList <> ("a.xml", "b.xml", "c.xml");

  @NonNull
  private static ProfileResult _createProfile (final DocumentProfile... aDocs)
  {
    return new ProfileResult (STYLE, 1, false, false, new CommonsArrayList <> (), new CommonsArrayList <> (aDocs));
  }

  @Test
  public void testEqual ()
  {
    // Results without ID: synthetic names in the profile, "?" in the pipeline
    final ProfileResult aProfile = _createProfile (new DocumentProfile ("a.xml",
                                                                        0,
                                                                        0,
                                                                        new CommonsArrayList <> ("BR-01", "p1/#2/#1"),
                                                                        null),
                                                   new DocumentProfile ("b.xml", 0, 0, new CommonsArrayList <> (), "boom"));
    final FidelityResult aResult = FidelityChecker.compare (aProfile,
                                                            "iso:saxon",
                                                            new CommonsArrayList <> (new SvrlSummary ("x",
                                                                                                      new CommonsArrayList <> (SvrlSummary.NO_ID,
                                                                                                                               "BR-01"),
                                                                                                      1,
                                                                                                      null),
                                                                                     SvrlSummary.createError ("boom")),
                                                            NAMES);
    assertTrue (aResult.toString (), aResult.isFaithful ());
    assertEquals (2, aResult.documents ().size ());
  }

  @Test
  public void testDifferent ()
  {
    final ProfileResult aProfile = _createProfile (new DocumentProfile ("a.xml",
                                                                        0,
                                                                        0,
                                                                        new CommonsArrayList <> ("BR-01", "BR-01", "BR-03"),
                                                                        null));
    final FidelityResult aResult = FidelityChecker.compare (aProfile,
                                                            "iso:saxon",
                                                            new CommonsArrayList <> (new SvrlSummary ("x",
                                                                                                      new CommonsArrayList <> ("BR-01",
                                                                                                                               "BR-02"),
                                                                                                      1,
                                                                                                      null)),
                                                            NAMES);
    assertFalse (aResult.isFaithful ());
    assertEquals (new CommonsArrayList <> ("BR-02"), aResult.documents ().getFirstOrNull ().missingInProfile ());
    assertEquals (new CommonsArrayList <> ("BR-01", "BR-03"), aResult.documents ().getFirstOrNull ().extraInProfile ());
  }

  @Test
  public void testPipelineErrorButNotInProfile ()
  {
    final ProfileResult aProfile = _createProfile (new DocumentProfile ("a.xml", 0, 0, new CommonsArrayList <> (), null));
    final FidelityResult aResult = FidelityChecker.compare (aProfile,
                                                            "iso:saxon",
                                                            new CommonsArrayList <> (SvrlSummary.createError ("boom")),
                                                            NAMES);
    assertFalse (aResult.isFaithful ());
  }
}
