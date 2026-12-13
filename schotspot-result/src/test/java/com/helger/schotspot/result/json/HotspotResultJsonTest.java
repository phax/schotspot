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
package com.helger.schotspot.result.json;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;

import org.junit.Test;

import com.helger.io.file.SimpleFileIO;
import com.helger.json.IJsonObject;
import com.helger.schotspot.result.CSchotspotResult;
import com.helger.schotspot.result.CSchotspotResultTestFiles;
import com.helger.schotspot.result.model.EExpressionKind;
import com.helger.schotspot.result.model.HotspotRunResult;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.result.model.TargetBenchmarkResult;

/**
 * Test class for {@link HotspotResultJson}.
 *
 * @author Philip Helger
 */
public final class HotspotResultJsonTest
{
  @Test
  public void testReadFixture ()
  {
    final HotspotRunResult aResult = CSchotspotResultTestFiles.readSimpleQuick ();
    assertEquals (CSchotspotResult.FORMAT_VERSION, aResult.formatVersion ());
    assertEquals (3, aResult.documents ().size ());
    assertNotNull (aResult.benchmark ());
    assertEquals (4, aResult.benchmark ().targets ().size ());
    for (final TargetBenchmarkResult aTarget : aResult.benchmark ().targets ())
    {
      assertEquals (2, aTarget.forks ().size ());
      assertTrue (aTarget.hasMeasurements ());
    }
    assertNotNull (aResult.benchmark ().getTargetResult ("schxslt2:phoxtrot"));
    assertEquals (2, aResult.profiles ().size ());
    assertNotNull (aResult.getProfile ("iso"));
    final ProfileResult aSchXslt2 = aResult.getProfile ("schxslt2");
    assertNotNull (aSchXslt2);
    // Schematron expressions and parts of the generated XSLT
    assertTrue (aSchXslt2.expressions ().containsAny (x -> x.ref ().kind () == EExpressionKind.TEST && x.evaluations () > 0));
    assertTrue (aSchXslt2.expressions ().containsAny (x -> !x.ref ().kind ().isSchematron ()));
  }

  @Test
  public void testRoundTrip ()
  {
    final HotspotRunResult aResult = CSchotspotResultTestFiles.readSimpleQuick ();
    final String sJson = HotspotResultJson.getAsString (aResult);
    // The raw data reproduces the identical JSON, including all derived values
    assertEquals (sJson, HotspotResultJson.getAsString (HotspotResultJson.read (HotspotResultJson.getAsJson (aResult))));
    // ... and the file written by schotspot (compared as text: the JSON reader keeps numbers as
    // written, a recomputed double may print differently)
    assertEquals (SimpleFileIO.getFileAsString (CSchotspotResultTestFiles.SIMPLE_QUICK, StandardCharsets.UTF_8),
                  sJson);
  }

  @Test
  public void testUnknownFormatVersion ()
  {
    final IJsonObject aObj = HotspotResultJson.getAsJson (CSchotspotResultTestFiles.readSimpleQuick ());
    aObj.add (CSchotspotResult.FORMAT_VERSION_NAME, CSchotspotResult.FORMAT_VERSION + 1);
    try
    {
      HotspotResultJson.read (aObj);
      fail ();
    }
    catch (final IllegalArgumentException ex)
    {
      assertTrue (ex.getMessage ().contains ("format version"));
    }
  }
}
