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
package com.helger.schotspot.result.model;

import java.io.File;
import java.io.IOException;

import org.jspecify.annotations.NonNull;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.schotspot.result.util.DigestHelper;

/**
 * One document of a run, identified by its content so that runs can be matched even if the files
 * moved.
 *
 * @param path
 *        The path as given. Never <code>null</code>.
 * @param name
 *        The file name. Never <code>null</code>.
 * @param sizeBytes
 *        The file size.
 * @param sha256
 *        The SHA-256 of the content. Never <code>null</code>.
 * @author Philip Helger
 */
public record DocumentInfo (@NonNull String path, @NonNull String name, long sizeBytes, @NonNull String sha256)
{
  public DocumentInfo
  {
    ValueEnforcer.notNull (path, "Path");
    ValueEnforcer.notNull (name, "Name");
    ValueEnforcer.notNull (sha256, "SHA256");
  }

  /**
   * @param aFile
   *        The file. May not be <code>null</code>.
   * @return The information. Never <code>null</code>.
   * @throws IOException
   *         If the file cannot be read
   */
  @NonNull
  public static DocumentInfo create (@NonNull final File aFile) throws IOException
  {
    ValueEnforcer.notNull (aFile, "File");
    return new DocumentInfo (aFile.getPath (), aFile.getName (), aFile.length (), DigestHelper.getDigest (aFile));
  }
}
