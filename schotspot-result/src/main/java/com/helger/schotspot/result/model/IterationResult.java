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

import org.jspecify.annotations.NonNull;

import com.helger.base.enforce.ValueEnforcer;

/**
 * One measured (or warm-up) iteration of a fork: several passes over all documents. All values are
 * normalised to one pass.
 *
 * @param passes
 *        The number of passes over all documents in this iteration, &gt; 0.
 * @param nanosPerPass
 *        Wall clock nanoseconds of one pass over all documents.
 * @param allocatedBytesPerPass
 *        Bytes allocated by all threads of the JVM during one pass, or <code>-1</code> if the JVM
 *        cannot measure it.
 * @param gcCount
 *        Garbage collections during the whole iteration.
 * @param gcMillis
 *        Milliseconds spent in garbage collections during the whole iteration (as reported by the
 *        JVM, which may overlap with application time for concurrent collectors).
 * @param documentNanosPerPass
 *        Nanoseconds of one validation of each document, in the order of the documents. Never
 *        <code>null</code>.
 * @author Philip Helger
 */
public record IterationResult (int passes,
                               long nanosPerPass,
                               long allocatedBytesPerPass,
                               long gcCount,
                               long gcMillis,
                               long @NonNull [] documentNanosPerPass)
{
  public IterationResult
  {
    ValueEnforcer.isGT0 (passes, "Passes");
    ValueEnforcer.notNull (documentNanosPerPass, "DocumentNanosPerPass");
    documentNanosPerPass = documentNanosPerPass.clone ();
  }

  /**
   * @return A copy of the per document times. Never <code>null</code>.
   */
  @Override
  public long @NonNull [] documentNanosPerPass ()
  {
    return documentNanosPerPass.clone ();
  }
}
