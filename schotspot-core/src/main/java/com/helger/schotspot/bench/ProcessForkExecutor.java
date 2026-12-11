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
package com.helger.schotspot.bench;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.io.file.SimpleFileIO;
import com.helger.json.IJsonObject;
import com.helger.json.serialize.JsonWriterSettings;
import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.model.ForkResult;

/**
 * Runs every fork in a new JVM, so that every measurement starts with a fresh heap, fresh JIT state
 * and nothing that ran before. The child JVM uses the same Java runtime and class path as this one,
 * the configured heap for both <code>-Xms</code> and <code>-Xmx</code> (so that heap resizing does
 * not disturb the measurement) and the additional JVM arguments of the settings. Request and result
 * are exchanged as JSON files; the console output of the child goes into a log file, whose end is
 * returned as error message if the child fails.
 *
 * @author Philip Helger
 */
@Immutable
public final class ProcessForkExecutor implements IForkExecutor
{
  /** Characters of the child's log that are reported if it fails */
  private static final int LOG_TAIL_CHARS = 2000;

  private final int m_nHeapMB;
  private final ICommonsList <String> m_aJvmArgs;
  private final int m_nTimeoutMinutes;

  /**
   * @param aSettings
   *        The settings with heap, JVM arguments and timeout. May not be <code>null</code>.
   */
  public ProcessForkExecutor (@NonNull final BenchmarkSettings aSettings)
  {
    ValueEnforcer.notNull (aSettings, "Settings");
    m_nHeapMB = aSettings.getEffectiveHeapMB ();
    m_aJvmArgs = aSettings.getAllJvmArgs ();
    m_nTimeoutMinutes = aSettings.getForkTimeoutMinutes ();
  }

  @NonNull
  private static File _createTempFile (@NonNull final String sSuffix) throws IOException
  {
    final File ret = File.createTempFile ("schotspot-fork-", sSuffix);
    ret.deleteOnExit ();
    return ret;
  }

  @NonNull
  private static String _getLogTail (@NonNull final File aLogFile)
  {
    final String sLog = StringHelper.trim (SimpleFileIO.getFileAsString (aLogFile, StandardCharsets.UTF_8));
    if (StringHelper.isEmpty (sLog))
      return "no output";
    return sLog.length () <= LOG_TAIL_CHARS ? sLog : "..." + sLog.substring (sLog.length () - LOG_TAIL_CHARS);
  }

  /**
   * @return The arguments of the child JVM before the main class: heap, additional arguments, class
   *         path. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllChildJvmArgs ()
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    ret.add ("-Xms" + m_nHeapMB + "m");
    ret.add ("-Xmx" + m_nHeapMB + "m");
    ret.addAll (m_aJvmArgs);
    return ret;
  }

  @NonNull
  public ForkResult execute (@NonNull final ForkRequest aRequest)
  {
    ValueEnforcer.notNull (aRequest, "Request");

    File aRequestFile = null;
    File aResultFile = null;
    File aLogFile = null;
    try
    {
      aRequestFile = _createTempFile (".request.json");
      aResultFile = _createTempFile (".result.json");
      aLogFile = _createTempFile (".log");
      if (SimpleFileIO.writeFile (aRequestFile,
                                  ForkJson.getAsJson (aRequest).getAsJsonString (JsonWriterSettings.DEFAULT_SETTINGS),
                                  StandardCharsets.UTF_8)
                      .isFailure ())
        return ForkResult.createError (aRequest.target ().getAsResultTarget (),
                                       aRequest.forkIndex (),
                                       0,
                                       "Failed to write the fork request '" + aRequestFile + "'");

      final ICommonsList <String> aCmd = new CommonsArrayList <> ();
      aCmd.add (new File (new File (System.getProperty ("java.home"), "bin"), "java").getAbsolutePath ());
      aCmd.addAll (getAllChildJvmArgs ());
      aCmd.add ("-cp");
      aCmd.add (System.getProperty ("java.class.path"));
      aCmd.add (ForkMain.class.getName ());
      aCmd.add (aRequestFile.getAbsolutePath ());
      aCmd.add (aResultFile.getAbsolutePath ());

      final Process aProcess = new ProcessBuilder (aCmd).redirectErrorStream (true).redirectOutput (aLogFile).start ();
      if (!aProcess.waitFor (m_nTimeoutMinutes, TimeUnit.MINUTES))
      {
        aProcess.destroyForcibly ();
        return ForkResult.createError (aRequest.target ().getAsResultTarget (),
                                       aRequest.forkIndex (),
                                       0,
                                       "The fork JVM did not finish within " + m_nTimeoutMinutes + " minutes");
      }
      final int nExitCode = aProcess.exitValue ();
      final IJsonObject aResultJson = HotspotResultJson.readObjectFromFile (aResultFile);
      if (aResultJson != null)
        return HotspotResultJson.readForkResult (aResultJson);
      return ForkResult.createError (aRequest.target ().getAsResultTarget (),
                                     aRequest.forkIndex (),
                                     0,
                                     "The fork JVM ended with exit code " + nExitCode + " and no result: " + _getLogTail (aLogFile));
    }
    catch (final IOException | RuntimeException ex)
    {
      return ForkResult.createError (aRequest.target ().getAsResultTarget (),
                                     aRequest.forkIndex (),
                                     0,
                                     "Failed to run the fork JVM: " + ex.getClass ().getName () + ": " + ex.getMessage ());
    }
    catch (final InterruptedException ex)
    {
      Thread.currentThread ().interrupt ();
      return ForkResult.createError (aRequest.target ().getAsResultTarget (), aRequest.forkIndex (), 0, "Interrupted while waiting for the fork JVM");
    }
    finally
    {
      if (aRequestFile != null)
        aRequestFile.delete ();
      if (aResultFile != null)
        aResultFile.delete ();
      if (aLogFile != null)
        aLogFile.delete ();
    }
  }
}
