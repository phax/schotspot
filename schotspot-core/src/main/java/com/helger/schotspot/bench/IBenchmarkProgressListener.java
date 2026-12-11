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

import com.helger.schotspot.result.model.ForkResult;

/**
 * Callback for the progress of a benchmark, e.g. for console output.
 *
 * @author Philip Helger
 */
public interface IBenchmarkProgressListener
{
  /**
   * Called before a fork starts.
   *
   * @param aRequest
   *        The request of the fork. Never <code>null</code>.
   * @param nForkNumber
   *        The 1-based number of this fork among all forks of the benchmark.
   * @param nForkCount
   *        The number of all forks of the benchmark.
   */
  default void onForkStart (@NonNull final ForkRequest aRequest, final int nForkNumber, final int nForkCount)
  {}

  /**
   * Called after a fork ended.
   *
   * @param aResult
   *        The result of the fork. Never <code>null</code>.
   */
  default void onForkEnd (@NonNull final ForkResult aResult)
  {}
}
