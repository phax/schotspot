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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.model.HotspotRunResult;

import picocli.CommandLine;

/**
 * Test class for {@link SchotspotCli}: <code>run</code> in quick mode with a single target in this
 * JVM, then <code>report</code> and <code>compare</code> on its result.
 *
 * @author Philip Helger
 */
public final class SchotspotCliTest
{
  private static final String DIR = "src/test/resources/simple/";

  @Rule
  public final TemporaryFolder m_aTempFolder = new TemporaryFolder ();

  private static int _execute (final StringWriter aOut, final String... aArgs)
  {
    final CommandLine aCmd = SchotspotCli.createCommandLine ();
    aCmd.setOut (new PrintWriter (aOut));
    aCmd.setErr (new PrintWriter (aOut));
    return aCmd.execute (aArgs);
  }

  @Test
  public void testRunReportCompare () throws Exception
  {
    final File aOutDir = m_aTempFolder.newFolder ("out");
    final StringWriter aOut = new StringWriter ();
    final int nExit = _execute (aOut,
                                "run",
                                "--quick",
                                "--no-fork",
                                "--style",
                                "iso",
                                "--processor",
                                "saxon",
                                "--warmup",
                                "1",
                                "--max-warmup",
                                "1",
                                "--iterations",
                                "2",
                                "--iteration-ms",
                                "20",
                                "--profile-warmup-ms",
                                "0",
                                "-o",
                                aOutDir.getPath (),
                                "--name",
                                "simple",
                                DIR + "orders.sch",
                                DIR);
    assertEquals (aOut.toString (), SchotspotCli.EXIT_OK, nExit);
    final File aJson = new File (aOutDir, "simple.json");
    assertTrue (aJson.isFile ());
    assertTrue (new File (aOutDir, "simple.md").isFile ());

    final HotspotRunResult aResult = HotspotResultJson.readFromFile (aJson);
    assertEquals (3, aResult.documents ().size ());
    assertEquals (1, aResult.benchmark ().targets ().size ());
    assertEquals ("iso:saxon", aResult.benchmark ().targets ().getFirstOrNull ().target ().getID ());
    assertTrue (aResult.settings ().quick ());

    final File aReport = new File (aOutDir, "again.md");
    assertEquals (SchotspotCli.EXIT_OK, _execute (new StringWriter (), "report", aJson.getPath (), "-o", aReport.getPath ()));
    assertEquals (Files.readString (new File (aOutDir, "simple.md").toPath (), StandardCharsets.UTF_8),
                  Files.readString (aReport.toPath (), StandardCharsets.UTF_8));

    final File aComparison = new File (aOutDir, "comparison.md");
    assertEquals (SchotspotCli.EXIT_OK,
                  _execute (new StringWriter (),
                            "compare",
                            "--fail-on-regression",
                            aJson.getPath (),
                            aJson.getPath (),
                            "-o",
                            aComparison.getPath ()));
    assertTrue (aComparison.isFile ());
    assertTrue (new File (aOutDir, "comparison.json").isFile ());
  }

  @Test
  public void testStyleIDs ()
  {
    // Styles are given by their ID, case-insensitive
    final CommandLine aCmd = SchotspotCli.createCommandLine ();
    aCmd.parseArgs ("run", "--style", "schxslt-xslt1,SCHXSLT", "--style", "iso", "--style", "pure-xslt", DIR + "orders.sch", DIR);
    final RunCommand aRun = aCmd.getSubcommands ().get ("run").getCommand ();
    assertEquals (new CommonsArrayList <> (EDispatchStyle.SCHXSLT1_XSLT1,
                                           EDispatchStyle.SCHXSLT1,
                                           EDispatchStyle.ISO,
                                           EDispatchStyle.PURE_XSLT),
                  aRun.m_aStyles);
  }

  @Test
  public void testUsageErrors ()
  {
    assertEquals (SchotspotCli.EXIT_USAGE, _execute (new StringWriter ()));
    assertEquals (SchotspotCli.EXIT_USAGE, _execute (new StringWriter (), "run", DIR + "orders.sch"));
    assertEquals (SchotspotCli.EXIT_USAGE, _execute (new StringWriter (), "run", "--style", "unknown", DIR + "orders.sch", DIR));
    assertEquals (SchotspotCli.EXIT_ERROR, _execute (new StringWriter (), "run", "does-not-exist.sch", DIR));
  }
}
