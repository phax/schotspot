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
package com.helger.schotspot.result;

import java.io.File;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.schotspot.result.json.HotspotResultJson;
import com.helger.schotspot.result.model.HotspotRunResult;

/**
 * Test files of the result library.
 *
 * @author Philip Helger
 */
@Immutable
public final class CSchotspotResultTestFiles
{
  /**
   * A real result of schotspot in quick mode (2 forks, all 4 targets, both profiles) on its small
   * test Schematron with 3 documents
   */
  public static final File SIMPLE_QUICK = new File ("src/test/resources/results/simple-quick.json");

  private CSchotspotResultTestFiles ()
  {}

  /**
   * @return {@link #SIMPLE_QUICK} read. Never <code>null</code>.
   */
  @NonNull
  public static HotspotRunResult readSimpleQuick ()
  {
    return HotspotResultJson.readFromFile (SIMPLE_QUICK);
  }
}
