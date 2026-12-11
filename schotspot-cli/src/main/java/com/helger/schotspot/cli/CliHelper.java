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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.io.file.SimpleFileIO;

/**
 * Helpers of the commands.
 *
 * @author Philip Helger
 */
@Immutable
final class CliHelper
{
  private CliHelper ()
  {}

  /**
   * @param aPaths
   *        Files or directories (searched recursively for <code>*.xml</code>). May not be
   *        <code>null</code>.
   * @return The XML files, directories sorted by path. Never <code>null</code>.
   * @throws IOException
   *         If a directory cannot be read
   */
  @NonNull
  static ICommonsList <File> collectXmlFiles (@NonNull final List <File> aPaths) throws IOException
  {
    final ICommonsList <File> ret = new CommonsArrayList <> ();
    for (final File aPath : aPaths)
      if (aPath.isDirectory ())
        try (final Stream <Path> aStream = Files.walk (aPath.toPath ()))
        {
          aStream.filter (Files::isRegularFile)
                 .filter (x -> x.getFileName ().toString ().toLowerCase (Locale.ROOT).endsWith (".xml"))
                 .sorted ()
                 .forEach (x -> ret.add (x.toFile ()));
        }
      else
        ret.add (aPath);
    return ret;
  }

  /**
   * Write a UTF-8 text file, creating the parent directories.
   *
   * @param aFile
   *        The file. May not be <code>null</code>.
   * @param sContent
   *        The content. May not be <code>null</code>.
   * @throws IOException
   *         If writing fails
   */
  static void writeText (@NonNull final File aFile, @NonNull final String sContent) throws IOException
  {
    Files.createDirectories (aFile.getAbsoluteFile ().getParentFile ().toPath ());
    if (SimpleFileIO.writeFile (aFile, sContent, StandardCharsets.UTF_8).isFailure ())
      throw new IOException ("Failed to write '" + aFile + "'");
  }
}
