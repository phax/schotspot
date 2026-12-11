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
package com.helger.schotspot.result.util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHex;

/**
 * SHA-256 digests as lower case hex strings, to identify documents and outputs across runs.
 *
 * @author Philip Helger
 */
@Immutable
public final class DigestHelper
{
  private static final String ALGORITHM = "SHA-256";

  private DigestHelper ()
  {}

  @NonNull
  private static MessageDigest _createDigest ()
  {
    try
    {
      return MessageDigest.getInstance (ALGORITHM);
    }
    catch (final NoSuchAlgorithmException ex)
    {
      // Every Java runtime must support SHA-256
      throw new IllegalStateException ("The digest algorithm " + ALGORITHM + " is not supported", ex);
    }
  }

  /**
   * @param sText
   *        The text. May not be <code>null</code>.
   * @return The SHA-256 of the UTF-8 bytes of the text. Never <code>null</code>.
   */
  @NonNull
  public static String getDigest (@NonNull final String sText)
  {
    ValueEnforcer.notNull (sText, "Text");
    return StringHex.getHexEncoded (_createDigest ().digest (sText.getBytes (StandardCharsets.UTF_8)));
  }

  /**
   * @param aFile
   *        The file. May not be <code>null</code>.
   * @return The SHA-256 of the file content. Never <code>null</code>.
   * @throws IOException
   *         If the file cannot be read
   */
  @NonNull
  public static String getDigest (@NonNull final File aFile) throws IOException
  {
    ValueEnforcer.notNull (aFile, "File");
    final MessageDigest aDigest = _createDigest ();
    try (final InputStream aIS = Files.newInputStream (aFile.toPath ()))
    {
      final byte [] aBuffer = new byte [64 * 1024];
      int nRead;
      while ((nRead = aIS.read (aBuffer)) > 0)
        aDigest.update (aBuffer, 0, nRead);
    }
    return StringHex.getHexEncoded (aDigest.digest ());
  }
}
