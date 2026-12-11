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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.NonNull;
import org.w3c.dom.Document;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringImplode;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.result.model.SvrlSummary;
import com.helger.schotspot.result.util.DigestHelper;

/**
 * Creates the {@link SvrlSummary} of a validation from its SVRL document.
 *
 * @author Philip Helger
 */
@Immutable
public final class SvrlSummaryCreator
{
  private static final Pattern ID = Pattern.compile (" id=\"([^\"]*)\"");

  private SvrlSummaryCreator ()
  {}

  /**
   * @param aSVRL
   *        The SVRL. May not be <code>null</code>.
   * @return The summary: digest of the canonical results, their sorted IDs and the number of fired
   *         rules. Never <code>null</code>.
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
      aIDs.add (aMatcher.find () ? aMatcher.group (1) : SvrlSummary.NO_ID);
    }
    aIDs.sort (String::compareTo);
    return new SvrlSummary (DigestHelper.getDigest (StringImplode.getImploded ('\n', aLines)),
                            aIDs,
                            SvrlCanonicaliser.getFiredRuleCount (aSVRL),
                            null);
  }
}
