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
package com.helger.schotspot.result.analysis;

import java.util.List;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.result.model.DocumentProfile;
import com.helger.schotspot.result.model.FidelityResult;
import com.helger.schotspot.result.model.FidelityResult.DocumentFidelity;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.result.model.SvrlSummary;

/**
 * Compares the profile of a dispatch style with the output of a real pipeline of the same style:
 * per document the failed asserts and successful reports must be the same (results without ID are
 * compared as {@link SvrlSummary#NO_ID}).
 *
 * @author Philip Helger
 */
@Immutable
public final class FidelityChecker
{
  private FidelityChecker ()
  {}

  /**
   * Compare two sorted lists as multisets.
   *
   * @return The elements of the first list that the second does not contain (with multiplicity).
   */
  @NonNull
  private static ICommonsList <String> _getMissing (@NonNull final List <String> aSortedA,
                                                    @NonNull final List <String> aSortedB)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    int nIndexA = 0;
    int nIndexB = 0;
    while (nIndexA < aSortedA.size ())
    {
      if (nIndexB >= aSortedB.size ())
      {
        ret.add (aSortedA.get (nIndexA++));
        continue;
      }

      final int nCmp = aSortedA.get (nIndexA).compareTo (aSortedB.get (nIndexB));
      if (nCmp == 0)
      {
        nIndexA++;
        nIndexB++;
      }
      else
        if (nCmp < 0)
          ret.add (aSortedA.get (nIndexA++));
        else
          nIndexB++;
    }
    return ret;
  }

  /**
   * Compare the profile of a style with the output of a real pipeline.
   *
   * @param aProfile
   *        The profile. May not be <code>null</code>.
   * @param sReferenceTargetID
   *        The ID of the pipeline. May not be <code>null</code>.
   * @param aOutputs
   *        The output of the pipeline per document, in the order of the profile documents. May not
   *        be <code>null</code>.
   * @param aDocumentNames
   *        The document names. May not be <code>null</code>.
   * @return The fidelity. Never <code>null</code>.
   */
  @NonNull
  public static FidelityResult compare (@NonNull final ProfileResult aProfile,
                                        @NonNull final String sReferenceTargetID,
                                        @NonNull final List <SvrlSummary> aOutputs,
                                        @NonNull final List <String> aDocumentNames)
  {
    ValueEnforcer.notNull (aProfile, "Profile");
    ValueEnforcer.notNull (sReferenceTargetID, "ReferenceTargetID");
    ValueEnforcer.notNull (aOutputs, "Outputs");
    ValueEnforcer.notNull (aDocumentNames, "DocumentNames");

    final ICommonsList <DocumentFidelity> aDocs = new CommonsArrayList <> ();
    for (int i = 0; i < Math.min (aOutputs.size (), aProfile.documents ().size ()); ++i)
    {
      final SvrlSummary aPipeline = aOutputs.get (i);
      final DocumentProfile aDocProfile = aProfile.documents ().get (i);
      final String sName = i < aDocumentNames.size () ? aDocumentNames.get (i) : aDocProfile.documentName ();
      if (!aPipeline.isSuccess ())
      {
        // The pipeline failed with a runtime error; the profiler must have seen an error too
        final boolean bEqual = aDocProfile.errorMessage () != null;
        aDocs.add (new DocumentFidelity (sName,
                                         bEqual,
                                         new CommonsArrayList <> (),
                                         new CommonsArrayList <> (),
                                         "The pipeline failed: " +
                                                                     aPipeline.errorMessage () +
                                                                     (bEqual ? "" : "; the profiler had no error")));
        continue;
      }
      final ICommonsList <String> aPipelineIDs = SvrlSummary.getNormalisedIDs (aPipeline.resultIDs ());
      final ICommonsList <String> aProfileIDs = SvrlSummary.getNormalisedIDs (aDocProfile.firedResults ());
      final ICommonsList <String> aMissing = _getMissing (aPipelineIDs, aProfileIDs);
      final ICommonsList <String> aExtra = _getMissing (aProfileIDs, aPipelineIDs);
      aDocs.add (new DocumentFidelity (sName,
                                       aMissing.isEmpty () && aExtra.isEmpty (),
                                       aMissing,
                                       aExtra,
                                       aDocProfile.errorMessage () == null ? null
                                                                           : "Profiler evaluation error: " +
                                                                             aDocProfile.errorMessage ()));
    }
    return new FidelityResult (aProfile.style (), sReferenceTargetID, aDocs, null);
  }
}
