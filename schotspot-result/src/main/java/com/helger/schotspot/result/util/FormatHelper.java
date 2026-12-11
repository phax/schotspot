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

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;

/**
 * Number formatting for the reports. Doubles are formatted with {@link Locale#ROOT}.
 *
 * @author Philip Helger
 */
@Immutable
public final class FormatHelper
{
  private FormatHelper ()
  {}

  /**
   * @param dNanos
   *        Nanoseconds.
   * @return The value in a fitting unit with three significant digits, e.g. <code>12.3 ms</code>.
   *         Never <code>null</code>.
   */
  @NonNull
  public static String getDuration (final double dNanos)
  {
    final double dAbs = Math.abs (dNanos);
    if (dAbs >= 1e9)
      return String.format (Locale.ROOT, "%.2f s", Double.valueOf (dNanos / 1e9));
    if (dAbs >= 1e6)
      return String.format (Locale.ROOT, dAbs >= 1e8 ? "%.0f ms" : dAbs >= 1e7 ? "%.1f ms" : "%.2f ms", Double.valueOf (dNanos / 1e6));
    if (dAbs >= 1e3)
      return String.format (Locale.ROOT, dAbs >= 1e5 ? "%.0f µs" : dAbs >= 1e4 ? "%.1f µs" : "%.2f µs", Double.valueOf (dNanos / 1e3));
    return String.format (Locale.ROOT, "%.0f ns", Double.valueOf (dNanos));
  }

  /**
   * @param dBytes
   *        Bytes, negative if not measured.
   * @return The value in a fitting unit, e.g. <code>1.5 MB</code>, or <code>n/a</code>. Never
   *         <code>null</code>.
   */
  @NonNull
  public static String getBytes (final double dBytes)
  {
    if (dBytes < 0)
      return "n/a";
    if (dBytes >= 1024d * 1024 * 1024)
      return String.format (Locale.ROOT, "%.2f GB", Double.valueOf (dBytes / (1024d * 1024 * 1024)));
    if (dBytes >= 1024d * 1024)
      return String.format (Locale.ROOT, "%.1f MB", Double.valueOf (dBytes / (1024d * 1024)));
    if (dBytes >= 1024d)
      return String.format (Locale.ROOT, "%.1f KB", Double.valueOf (dBytes / 1024d));
    return String.format (Locale.ROOT, "%.0f B", Double.valueOf (dBytes));
  }

  /**
   * @param dFraction
   *        A fraction, e.g. <code>0.123</code>.
   * @return The percentage with one decimal, e.g. <code>12.3 %</code>. Never <code>null</code>.
   */
  @NonNull
  public static String getPercent (final double dFraction)
  {
    return String.format (Locale.ROOT, "%.1f %%", Double.valueOf (dFraction * 100));
  }

  /**
   * @param dFraction
   *        A relative change, e.g. <code>-0.05</code>.
   * @return The signed percentage, e.g. <code>-5.0 %</code> or <code>+3.2 %</code>. Never
   *         <code>null</code>.
   */
  @NonNull
  public static String getSignedPercent (final double dFraction)
  {
    return String.format (Locale.ROOT, "%+.1f %%", Double.valueOf (dFraction * 100));
  }

  /**
   * @param dFactor
   *        A factor, e.g. <code>2.345</code>.
   * @return The factor with two decimals, e.g. <code>2.35x</code>. Never <code>null</code>.
   */
  @NonNull
  public static String getFactor (final double dFactor)
  {
    return String.format (Locale.ROOT, "%.2fx", Double.valueOf (dFactor));
  }

  /**
   * @param n
   *        A count.
   * @return The count with thousands separators, e.g. <code>1,234,567</code>. Never
   *         <code>null</code>.
   */
  @NonNull
  public static String getCount (final long n)
  {
    final String sDigits = Long.toString (Math.abs (n));
    final StringBuilder aSB = new StringBuilder ();
    for (int i = 0; i < sDigits.length (); ++i)
    {
      if (i > 0 && (sDigits.length () - i) % 3 == 0)
        aSB.append (',');
      aSB.append (sDigits.charAt (i));
    }
    return n < 0 ? "-" + aSB : aSB.toString ();
  }

  /**
   * @param sText
   *        The text. May not be <code>null</code>.
   * @param nMaxLength
   *        The maximum length, &gt; 3.
   * @return The text, shortened with <code>...</code> if longer. Never <code>null</code>.
   */
  @NonNull
  public static String getAbbreviated (@NonNull final String sText, final int nMaxLength)
  {
    final String s = sText.replaceAll ("\\s+", " ").trim ();
    return s.length () <= nMaxLength ? s : s.substring (0, nMaxLength - 3) + "...";
  }
}
