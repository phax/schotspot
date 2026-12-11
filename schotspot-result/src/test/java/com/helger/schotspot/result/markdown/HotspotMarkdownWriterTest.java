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
package com.helger.schotspot.result.markdown;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.schotspot.result.CSchotspotResultTestFiles;

/**
 * Test class for {@link HotspotMarkdownWriter}.
 *
 * @author Philip Helger
 */
public final class HotspotMarkdownWriterTest
{
  @Test
  public void testReport ()
  {
    final String sReport = HotspotMarkdownWriter.getAsMarkdown (CSchotspotResultTestFiles.readSimpleQuick ());
    assertTrue (sReport.contains ("# Schematron performance report"));
    assertTrue (sReport.contains ("## Warnings"));
    assertTrue (sReport.contains ("## End-to-end performance"));
    assertTrue (sReport.contains ("### Engine choice"));
    assertTrue (sReport.contains ("## Hotspots - ISO skeleton"));
    assertTrue (sReport.contains ("## Hotspots - SchXslt2"));
    assertTrue (sReport.contains ("`LIN-02`") || sReport.contains ("'LIN-02'"));
  }
}
