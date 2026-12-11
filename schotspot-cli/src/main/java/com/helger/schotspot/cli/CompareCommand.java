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
package com.helger.schotspot.cli;

import java.io.File;
import java.io.PrintWriter;
import java.util.concurrent.Callable;

import com.helger.json.serialize.JsonWriterSettings;
import com.helger.schotspot.result.compare.RunComparator;
import com.helger.schotspot.result.compare.RunComparison;
import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.json.RunComparisonJson;
import com.helger.schotspot.result.markdown.RunComparisonMarkdownWriter;
import com.helger.schotspot.result.model.HotspotRunResult;

import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/**
 * Command <code>compare</code>: compare two result files of <code>run</code>.
 *
 * @author Philip Helger
 */
@Command (name = "compare",
          mixinStandardHelpOptions = true,
          description = "Compare a result with a baseline result: end-to-end time per target (significant only if the confidence intervals do not overlap), results per document, and phoxtrot steps per expression.")
public final class CompareCommand implements Callable <Integer>
{
  @Spec
  CommandSpec m_aSpec;

  @Parameters (index = "0", paramLabel = "BASELINE", description = "The JSON result of the baseline run.")
  File m_aBaseline;

  @Parameters (index = "1", paramLabel = "CURRENT", description = "The JSON result of the current run.")
  File m_aCurrent;

  @Option (names = { "-o", "--out" }, paramLabel = "FILE", description = "Write the comparison as Markdown to this file (and as JSON next to it, with the extension .json). Default: print the Markdown.")
  File m_aOutFile;

  @Option (names = "--fail-on-regression", description = "Exit with code " + SchotspotCli.EXIT_FAILURE + " if a target is significantly slower.")
  boolean m_bFailOnRegression;

  public Integer call () throws Exception
  {
    final PrintWriter aOut = m_aSpec.commandLine ().getOut ();
    final HotspotRunResult aBaseline = HotspotResultJson.readFromFile (m_aBaseline);
    final HotspotRunResult aCurrent = HotspotResultJson.readFromFile (m_aCurrent);
    final RunComparison aComparison = RunComparator.compare (aBaseline, aCurrent);
    final String sMarkdown = RunComparisonMarkdownWriter.getAsMarkdown (aComparison);
    if (m_aOutFile != null)
    {
      CliHelper.writeText (m_aOutFile, sMarkdown);
      final String sPath = m_aOutFile.getPath ();
      final int nDot = sPath.lastIndexOf ('.');
      final File aJsonFile = new File ((nDot > sPath.lastIndexOf (File.separatorChar) ? sPath.substring (0, nDot) : sPath) + ".json");
      CliHelper.writeText (aJsonFile,
                           RunComparisonJson.getAsJson (aComparison).getAsJsonString (JsonWriterSettings.DEFAULT_SETTINGS_FORMATTED));
      aOut.println ("Comparison: " + m_aOutFile + " and " + aJsonFile);
    }
    else
      aOut.print (sMarkdown);
    aOut.flush ();
    if (m_bFailOnRegression && aComparison.hasRegression ())
      return Integer.valueOf (SchotspotCli.EXIT_FAILURE);
    return Integer.valueOf (SchotspotCli.EXIT_OK);
  }
}
