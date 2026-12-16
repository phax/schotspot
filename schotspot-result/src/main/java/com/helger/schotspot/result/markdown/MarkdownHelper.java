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
package com.helger.schotspot.result.markdown;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.cache.regex.RegExHelper;

/**
 * Masking of values in the Markdown reports. Values are written on one line (white space
 * collapsed). In table cells a <code>|</code> ends the cell: in plain text it is written as
 * <code>\|</code>, but a backslash in a code span stays a backslash in CommonMark (only GitHub
 * removes it in tables), so code with a <code>|</code> in a table cell is written as an HTML
 * <code>code</code> element instead, with the characters masked that would otherwise be Markdown or
 * HTML.
 *
 * @author Philip Helger
 */
@Immutable
public final class MarkdownHelper
{
  /** Characters that start inline Markdown (emphasis, links, code, strikethrough, GitHub math) */
  private static final String MARKDOWN_INLINE_CHARS = "\\`*_[]~$";

  private MarkdownHelper ()
  {}

  @Nonnegative
  private static int _getLongestBacktickRun (@NonNull final String s)
  {
    int nMax = 0;
    int nCurrent = 0;
    for (final char c : s.toCharArray ())
      if (c == '`')
      {
        nCurrent++;
        nMax = Math.max (nMax, nCurrent);
      }
      else
        nCurrent = 0;
    return nMax;
  }

  /**
   * @param s
   *        The text. May be <code>null</code>.
   * @return The text on one line, trimmed. Never <code>null</code>.
   */
  @NonNull
  public static String getText (@Nullable final String s)
  {
    return s == null ? "" : RegExHelper.stringReplacePattern ("\\s+", s, " ").trim ();
  }

  /**
   * @param s
   *        The text for a table cell. May be <code>null</code>.
   * @return The text on one line with <code>|</code> masked. Never <code>null</code>.
   */
  @NonNull
  public static String getTableText (@Nullable final String s)
  {
    return getText (s).replace ("|", "\\|");
  }

  /**
   * @param s
   *        The code outside of a table. May be <code>null</code>.
   * @return A code span on one line, with a fence longer than any backtick run in the code. Never
   *         <code>null</code>.
   */
  @NonNull
  public static String getCode (@Nullable final String s)
  {
    final String sText = getText (s);
    final String sFence = "`".repeat (_getLongestBacktickRun (sText) + 1);
    // A space keeps a backtick at the start or end apart from the fence (and is removed by the
    // renderer)
    final boolean bPad = sText.startsWith ("`") || sText.endsWith ("`");
    return bPad ? sFence + " " + sText + " " + sFence : sFence + sText + sFence;
  }

  /**
   * @param s
   *        The code for a table cell. May be <code>null</code>.
   * @return A code span, or an HTML <code>code</code> element if the code contains a
   *         <code>|</code>. Never <code>null</code>.
   */
  @NonNull
  public static String getTableCode (@Nullable final String s)
  {
    final String sText = getText (s);
    if (sText.indexOf ('|') < 0)
      return getCode (sText);

    final StringBuilder aSB = new StringBuilder (sText.length () + 32).append ("<code>");
    for (final char c : sText.toCharArray ())
      switch (c)
      {
        case '|' -> aSB.append ("&#124;");
        case '&' -> aSB.append ("&amp;");
        case '<' -> aSB.append ("&lt;");
        case '>' -> aSB.append ("&gt;");
        default ->
        {
          if (MARKDOWN_INLINE_CHARS.indexOf (c) >= 0)
            aSB.append ('\\');
          aSB.append (c);
        }
      }
    return aSB.append ("</code>").toString ();
  }
}
