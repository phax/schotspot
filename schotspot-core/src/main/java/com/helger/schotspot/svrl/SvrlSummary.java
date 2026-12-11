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
package com.helger.schotspot.svrl;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Document;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringImplode;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;

/**
 * The outcome of one validation of one document, condensed for comparisons: the digest of the
 * canonical failed asserts and successful reports (comparable between processors of the same
 * dispatch style), their IDs (comparable between dispatch styles and with the profiler) and the
 * number of fired rules.
 *
 * @param digest
 *        SHA-256 of the canonical results. <code>null</code> if the validation failed.
 * @param resultIDs
 *        The IDs of the failed asserts and successful reports, sorted; <code>?</code> for a result
 *        without ID. Never <code>null</code>.
 * @param firedRuleCount
 *        The number of <code>svrl:fired-rule</code> elements.
 * @param errorMessage
 *        The error if the validation failed. <code>null</code> on success.
 * @author Philip Helger
 */
public record SvrlSummary (@Nullable String digest,
                           @NonNull ICommonsList <String> resultIDs,
                           int firedRuleCount,
                           @Nullable String errorMessage)
{
  /** The placeholder for a result without ID */
  public static final String NO_ID = "?";

  private static final Pattern ID = Pattern.compile (" id=\"([^\"]*)\"");

  public SvrlSummary
  {
    ValueEnforcer.notNull (resultIDs, "ResultIDs");
    resultIDs = new CommonsArrayList <> (resultIDs);
  }

  /**
   * @return <code>true</code> if the validation ran and produced an SVRL.
   */
  public boolean isSuccess ()
  {
    return errorMessage == null;
  }

  /**
   * @param aSVRL
   *        The SVRL. May not be <code>null</code>.
   * @return The summary. Never <code>null</code>.
   */
  @NonNull
  public static SvrlSummary create (@NonNull final Document aSVRL)
  {
    ValueEnforcer.notNull (aSVRL, "SVRL");
    final ICommonsList <String> aLines = SvrlCanonicaliser.getCanonicalResults (aSVRL);
    final ICommonsList <String> aIDs = new CommonsArrayList <> ();
    for (final String sLine : aLines)
    {
      // The id attribute of the result element itself, not of a nested element
      final String sStartTag = sLine.substring (0, sLine.indexOf ('>') + 1);
      final Matcher aMatcher = ID.matcher (sStartTag);
      aIDs.add (aMatcher.find () ? aMatcher.group (1) : NO_ID);
    }
    aIDs.sort (String::compareTo);
    return new SvrlSummary (DigestHelper.getDigest (StringImplode.getImploded ('\n', aLines)),
                            aIDs,
                            SvrlCanonicaliser.getFiredRuleCount (aSVRL),
                            null);
  }

  /**
   * @param sErrorMessage
   *        The error. May not be <code>null</code>.
   * @return A summary of a failed validation. Never <code>null</code>.
   */
  @NonNull
  public static SvrlSummary createError (@NonNull final String sErrorMessage)
  {
    ValueEnforcer.notNull (sErrorMessage, "ErrorMessage");
    return new SvrlSummary (null, new CommonsArrayList <> (), 0, sErrorMessage);
  }

  /**
   * @param aIDs
   *        Result IDs. May not be <code>null</code>.
   * @return The IDs sorted, with every ID that is synthetic (contains <code>/#</code>, as the
   *         profiler names results without ID) replaced by {@link #NO_ID}. Never <code>null</code>.
   */
  @NonNull
  public static ICommonsList <String> getNormalisedIDs (@NonNull final List <String> aIDs)
  {
    ValueEnforcer.notNull (aIDs, "IDs");
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    for (final String s : aIDs)
      ret.add (s.contains ("/#") ? NO_ID : s);
    ret.sort (String::compareTo);
    return ret;
  }
}
