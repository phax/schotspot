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
package com.helger.schotspot.run;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.model.EDispatchStyle;

/**
 * Whether the profile of a dispatch style reproduces the results of a real pipeline of the same
 * style. The profile emulates the pipeline on phoxtrot; its cost numbers are only meaningful if it
 * reports the same failed asserts and successful reports per document.
 *
 * @param style
 *        The dispatch style. Never <code>null</code>.
 * @param referenceTargetID
 *        The ID of the pipeline compared with, e.g. <code>iso:saxon</code>. <code>null</code> if no
 *        pipeline could run.
 * @param documents
 *        The comparison per document. Never <code>null</code>.
 * @param errorMessage
 *        Why no comparison was possible. <code>null</code> otherwise.
 * @author Philip Helger
 */
public record FidelityResult (@NonNull EDispatchStyle style,
                              @Nullable String referenceTargetID,
                              @NonNull ICommonsList <DocumentFidelity> documents,
                              @Nullable String errorMessage)
{
  /**
   * The comparison of one document.
   *
   * @param document
   *        The document name. Never <code>null</code>.
   * @param equal
   *        <code>true</code> if profile and pipeline agree.
   * @param missingInProfile
   *        Result IDs only the pipeline reported. Never <code>null</code>.
   * @param extraInProfile
   *        Result IDs only the profile reported. Never <code>null</code>.
   * @param note
   *        Additional information, e.g. an evaluation error. May be <code>null</code>.
   */
  public record DocumentFidelity (@NonNull String document,
                                  boolean equal,
                                  @NonNull ICommonsList <String> missingInProfile,
                                  @NonNull ICommonsList <String> extraInProfile,
                                  @Nullable String note)
  {
    public DocumentFidelity
    {
      ValueEnforcer.notNull (document, "Document");
      ValueEnforcer.notNull (missingInProfile, "MissingInProfile");
      ValueEnforcer.notNull (extraInProfile, "ExtraInProfile");
      missingInProfile = new CommonsArrayList <> (missingInProfile);
      extraInProfile = new CommonsArrayList <> (extraInProfile);
    }
  }

  public FidelityResult
  {
    ValueEnforcer.notNull (style, "Style");
    ValueEnforcer.notNull (documents, "Documents");
    documents = new CommonsArrayList <> (documents);
  }

  /**
   * @return <code>true</code> if a comparison was possible and all documents agree.
   */
  public boolean isFaithful ()
  {
    return errorMessage == null && documents.isNotEmpty () && documents.containsNone (x -> !x.equal ());
  }
}
