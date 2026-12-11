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

import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.markdown.HotspotMarkdownWriter;

import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/**
 * Command <code>report</code>: create the Markdown report of a result file again.
 *
 * @author Philip Helger
 */
@Command (name = "report", mixinStandardHelpOptions = true, description = "Create the Markdown report from a JSON result of run.")
public final class ReportCommand implements Callable <Integer>
{
  @Spec
  CommandSpec m_aSpec;

  @Parameters (index = "0", paramLabel = "RESULT", description = "The JSON result.")
  File m_aResult;

  @Option (names = { "-o", "--out" }, paramLabel = "FILE", description = "Write the Markdown to this file. Default: print it.")
  File m_aOutFile;

  public Integer call () throws Exception
  {
    final PrintWriter aOut = m_aSpec.commandLine ().getOut ();
    final String sMarkdown = HotspotMarkdownWriter.getAsMarkdown (HotspotResultJson.readFromFile (m_aResult));
    if (m_aOutFile != null)
    {
      CliHelper.writeText (m_aOutFile, sMarkdown);
      aOut.println ("Report: " + m_aOutFile);
    }
    else
      aOut.print (sMarkdown);
    aOut.flush ();
    return Integer.valueOf (SchotspotCli.EXIT_OK);
  }
}
