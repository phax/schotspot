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
import java.nio.charset.StandardCharsets;

import com.helger.annotation.concurrent.Immutable;
import com.helger.io.file.SimpleFileIO;
import com.helger.json.IJsonObject;
import com.helger.json.serialize.JsonWriterSettings;
import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.model.ForkResult;

/**
 * Entry point of a forked JVM started by {@link ProcessForkExecutor}: reads the request, runs
 * {@link ForkWorkload} and writes the result.
 *
 * @author Philip Helger
 */
@Immutable
public final class ForkMain
{
  private ForkMain ()
  {}

  /**
   * @param aArgs
   *        Request file and result file.
   */
  public static void main (final String [] aArgs)
  {
    if (aArgs.length != 2)
    {
      System.err.println ("Usage: request-file result-file");
      System.exit (2);
      return;
    }
    final IJsonObject aRequestJson = HotspotResultJson.readObjectFromFile (new File (aArgs[0]));
    if (aRequestJson == null)
    {
      System.err.println ("Failed to read the request '" + aArgs[0] + "'");
      System.exit (2);
      return;
    }
    final ForkResult aResult = ForkWorkload.run (ForkJson.readRequest (aRequestJson));
    if (SimpleFileIO.writeFile (new File (aArgs[1]),
                                HotspotResultJson.getAsJson (aResult).getAsJsonString (JsonWriterSettings.DEFAULT_SETTINGS),
                                StandardCharsets.UTF_8)
                    .isFailure ())
    {
      System.err.println ("Failed to write the result to '" + aArgs[1] + "'");
      System.exit (1);
      return;
    }
    // Worker threads of the processors must not keep the JVM alive
    System.exit (0);
  }
}
