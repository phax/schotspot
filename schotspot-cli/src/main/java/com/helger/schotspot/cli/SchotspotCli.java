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

import java.util.concurrent.Callable;

import org.jspecify.annotations.NonNull;

import com.helger.schotspot.CSchotspotVersion;
import com.helger.schotspot.model.EDispatchStyle;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.HelpCommand;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;
import picocli.CommandLine.TypeConversionException;

/**
 * The command line client: measures the execution performance of a Schematron on Saxon and
 * phoxtrot with the ISO skeleton, SchXslt and SchXslt2, and finds its performance hotspots.
 *
 * @author Philip Helger
 */
@Command (name = "schotspot",
          mixinStandardHelpOptions = true,
          versionProvider = SchotspotCli.VersionProvider.class,
          description = "Measure the execution performance of a Schematron and find its performance hotspots.",
          subcommands = { RunCommand.class, CompareCommand.class, ReportCommand.class, HelpCommand.class })
public final class SchotspotCli implements Callable <Integer>
{
  /** Exit code: success */
  public static final int EXIT_OK = 0;
  /** Exit code: an expectation was not met (e.g. a regression in <code>compare</code>) */
  public static final int EXIT_FAILURE = 1;
  /** Exit code: invalid command line */
  public static final int EXIT_USAGE = CommandLine.ExitCode.USAGE;
  /** Exit code: a file could not be read or a technical error */
  public static final int EXIT_ERROR = 3;

  /**
   * Provides the version for <code>--version</code>.
   */
  public static final class VersionProvider implements CommandLine.IVersionProvider
  {
    /** Create a new version provider. Called by picocli. */
    public VersionProvider ()
    {}

    @NonNull
    public String [] getVersion ()
    {
      return new String [] { "schotspot " + CSchotspotVersion.BUILD_VERSION + " (built " + CSchotspotVersion.BUILD_TIMESTAMP + ")" };
    }
  }

  /** The model of the top level command, for the usage message. Injected by picocli. */
  @Spec
  CommandSpec m_aSpec;

  public Integer call ()
  {
    // No sub command given
    m_aSpec.commandLine ().usage (m_aSpec.commandLine ().getErr ());
    return Integer.valueOf (EXIT_USAGE);
  }

  /**
   * @return A new command line with the exception handler of this client. Never
   *         <code>null</code>.
   */
  @NonNull
  public static CommandLine createCommandLine ()
  {
    final CommandLine ret = new CommandLine (new SchotspotCli ());
    ret.setCaseInsensitiveEnumValuesAllowed (true);
    // Styles by their ID (e.g. "schxslt-xslt1"), not by the name of the enum constant
    ret.registerConverter (EDispatchStyle.class, sValue -> {
      final EDispatchStyle eStyle = EDispatchStyle.getFromIDOrNull (sValue);
      if (eStyle == null)
        throw new TypeConversionException ("Unknown dispatch style '" + sValue + "'");
      return eStyle;
    });
    ret.setExecutionExceptionHandler ( (ex, aCmd, aParseResult) -> {
      aCmd.getErr ().println ("[error] " + ex.getClass ().getSimpleName () + ": " + ex.getMessage ());
      aCmd.getErr ().flush ();
      return EXIT_ERROR;
    });
    return ret;
  }

  public static void main (final String [] aArgs)
  {
    System.exit (createCommandLine ().execute (aArgs));
  }
}
