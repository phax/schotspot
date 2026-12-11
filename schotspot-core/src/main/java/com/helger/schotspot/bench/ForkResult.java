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
package com.helger.schotspot.bench;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.svrl.SvrlSummary;

/**
 * The result of one fork: one target measured in one JVM.
 *
 * @param target
 *        The target. Never <code>null</code>.
 * @param forkIndex
 *        The 0-based index of the fork among the forks of the target.
 * @param errorMessage
 *        Why the fork failed. <code>null</code> on success.
 * @param setupNanos
 *        Time to prepare the Schematron (conversion to XSLT and compilation) in a fresh JVM.
 * @param firstPassNanos
 *        Time of the first pass over all documents right after the setup (cold JVM): what a single
 *        validation in a new process costs on top of the setup.
 * @param warmupIterations
 *        The warm-up iterations. Never <code>null</code>.
 * @param warmupSteady
 *        <code>true</code> if the warm-up reached the steady state, <code>false</code> if it
 *        stopped at the maximum number of iterations.
 * @param iterations
 *        The measured iterations. Never <code>null</code>.
 * @param documents
 *        The outcome of the first validation of every document. Never <code>null</code>.
 * @param outputStable
 *        <code>true</code> if a validation after the measurement produced the same output as the
 *        first one for every document.
 * @author Philip Helger
 */
public record ForkResult (@NonNull BenchmarkTarget target,
                          int forkIndex,
                          @Nullable String errorMessage,
                          long setupNanos,
                          long firstPassNanos,
                          @NonNull ICommonsList <IterationResult> warmupIterations,
                          boolean warmupSteady,
                          @NonNull ICommonsList <IterationResult> iterations,
                          @NonNull ICommonsList <SvrlSummary> documents,
                          boolean outputStable)
{
  public ForkResult
  {
    ValueEnforcer.notNull (target, "Target");
    ValueEnforcer.notNull (warmupIterations, "WarmupIterations");
    ValueEnforcer.notNull (iterations, "Iterations");
    ValueEnforcer.notNull (documents, "Documents");
    warmupIterations = new CommonsArrayList <> (warmupIterations);
    iterations = new CommonsArrayList <> (iterations);
    documents = new CommonsArrayList <> (documents);
  }

  /**
   * @return <code>true</code> if the fork produced measurements.
   */
  public boolean isSuccess ()
  {
    return errorMessage == null && iterations.isNotEmpty ();
  }

  /**
   * @param aTarget
   *        The target. May not be <code>null</code>.
   * @param nForkIndex
   *        The fork index.
   * @param nSetupNanos
   *        The setup time so far.
   * @param sErrorMessage
   *        The error. May not be <code>null</code>.
   * @return A failed fork. Never <code>null</code>.
   */
  @NonNull
  public static ForkResult createError (@NonNull final BenchmarkTarget aTarget,
                                        final int nForkIndex,
                                        final long nSetupNanos,
                                        @NonNull final String sErrorMessage)
  {
    ValueEnforcer.notNull (sErrorMessage, "ErrorMessage");
    return new ForkResult (aTarget,
                           nForkIndex,
                           sErrorMessage,
                           nSetupNanos,
                           0,
                           new CommonsArrayList <> (),
                           false,
                           new CommonsArrayList <> (),
                           new CommonsArrayList <> (),
                           false);
  }
}
