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

import java.io.File;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.result.model.BenchmarkResult;

/**
 * Measures the end-to-end validation time of a Schematron on several targets. The default
 * implementation is {@link DefaultBenchmarkHarness}; another implementation (e.g. on top of JMH)
 * only has to deliver the same {@link BenchmarkResult}, so reports and comparisons stay unchanged.
 *
 * @author Philip Helger
 */
public interface IBenchmarkHarness
{
  /**
   * @param aSchematronFile
   *        The Schematron. May not be <code>null</code>.
   * @param aXmlFiles
   *        The documents, at least one. May not be <code>null</code>.
   * @param aTargets
   *        The targets, at least one. May not be <code>null</code>.
   * @param aSettings
   *        The settings. May not be <code>null</code>.
   * @param aListener
   *        An optional progress listener. May be <code>null</code>.
   * @return The result of all targets. Never <code>null</code>.
   */
  @NonNull
  BenchmarkResult run (@NonNull File aSchematronFile,
                       @NonNull List <File> aXmlFiles,
                       @NonNull List <BenchmarkTarget> aTargets,
                       @NonNull BenchmarkSettings aSettings,
                       @Nullable IBenchmarkProgressListener aListener);
}
