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

import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.model.BenchmarkTarget;

/**
 * What one fork has to measure.
 *
 * @param schematronFile
 *        The Schematron. Never <code>null</code>.
 * @param xmlFiles
 *        The documents, at least one. Never <code>null</code>.
 * @param target
 *        The target. Never <code>null</code>.
 * @param forkIndex
 *        The 0-based index of the fork among the forks of the target.
 * @param warmupIterations
 *        Minimum warm-up iterations, &ge; 0.
 * @param maxWarmupIterations
 *        Maximum warm-up iterations, &ge; warmupIterations.
 * @param measurementIterations
 *        Measured iterations, &gt; 0.
 * @param iterationMillis
 *        Minimum duration of an iteration, &gt; 0.
 * @param steadyStateThreshold
 *        The steady state threshold, &ge; 0.
 * @param gcBetweenIterations
 *        <code>true</code> to collect garbage before each measured iteration.
 * @author Philip Helger
 */
public record ForkRequest (@NonNull File schematronFile,
                           @NonNull ICommonsList <File> xmlFiles,
                           @NonNull BenchmarkTarget target,
                           int forkIndex,
                           int warmupIterations,
                           int maxWarmupIterations,
                           int measurementIterations,
                           long iterationMillis,
                           double steadyStateThreshold,
                           boolean gcBetweenIterations)
{
  public ForkRequest
  {
    ValueEnforcer.notNull (schematronFile, "SchematronFile");
    ValueEnforcer.notEmptyNoNullValue (xmlFiles, "XmlFiles");
    ValueEnforcer.notNull (target, "Target");
    ValueEnforcer.isGE0 (forkIndex, "ForkIndex");
    ValueEnforcer.isGE0 (warmupIterations, "WarmupIterations");
    ValueEnforcer.isTrue (maxWarmupIterations >= warmupIterations, "MaxWarmupIterations must be >= WarmupIterations");
    ValueEnforcer.isGT0 (measurementIterations, "MeasurementIterations");
    ValueEnforcer.isGT0 (iterationMillis, "IterationMillis");
    xmlFiles = new CommonsArrayList <> (xmlFiles);
  }

  /**
   * Create the request of one fork from the settings.
   *
   * @param aSchematronFile
   *        The Schematron. May not be <code>null</code>.
   * @param aXmlFiles
   *        The documents. May not be <code>null</code>.
   * @param aTarget
   *        The target. May not be <code>null</code>.
   * @param nForkIndex
   *        The 0-based fork index.
   * @param aSettings
   *        The settings. May not be <code>null</code>.
   * @return The request. Never <code>null</code>.
   */
  @NonNull
  public static ForkRequest create (@NonNull final File aSchematronFile,
                                    @NonNull final List <File> aXmlFiles,
                                    @NonNull final BenchmarkTarget aTarget,
                                    final int nForkIndex,
                                    @NonNull final BenchmarkSettings aSettings)
  {
    ValueEnforcer.notNull (aSettings, "Settings");
    return new ForkRequest (aSchematronFile,
                            new CommonsArrayList <> (aXmlFiles),
                            aTarget,
                            nForkIndex,
                            aSettings.getWarmupIterations (),
                            aSettings.getMaxWarmupIterations (),
                            aSettings.getMeasurementIterations (),
                            aSettings.getIterationMillis (),
                            aSettings.getSteadyStateThreshold (),
                            aSettings.isGcBetweenIterations ());
  }
}
