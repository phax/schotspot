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

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.result.model.BenchmarkResult;
import com.helger.schotspot.result.model.ForkResult;
import com.helger.schotspot.result.model.TargetBenchmarkResult;

/**
 * The default benchmark harness: runs the forks one after the other (never in parallel, which would
 * make them compete for CPU, memory bandwidth and caches) and interleaves the targets - round
 * <i>n</i> runs one fork of every target, in alternating order - so that a slow drift of the machine
 * (thermal throttling, background load) spreads over all targets instead of favouring the first.
 *
 * @author Philip Helger
 */
@Immutable
public final class DefaultBenchmarkHarness implements IBenchmarkHarness
{
  private final IForkExecutor m_aExecutorOverride;

  /**
   * Create a harness that runs every fork in a new JVM unless the settings say otherwise.
   */
  public DefaultBenchmarkHarness ()
  {
    m_aExecutorOverride = null;
  }

  /**
   * @param aExecutor
   *        The executor to use for every fork, regardless of the settings. May not be
   *        <code>null</code>.
   */
  public DefaultBenchmarkHarness (@NonNull final IForkExecutor aExecutor)
  {
    ValueEnforcer.notNull (aExecutor, "Executor");
    m_aExecutorOverride = aExecutor;
  }

  @NonNull
  public BenchmarkResult run (@NonNull final File aSchematronFile,
                              @NonNull final List <File> aXmlFiles,
                              @NonNull final List <BenchmarkTarget> aTargets,
                              @NonNull final BenchmarkSettings aSettings,
                              @Nullable final IBenchmarkProgressListener aListener)
  {
    ValueEnforcer.notNull (aSchematronFile, "SchematronFile");
    ValueEnforcer.notEmptyNoNullValue (aXmlFiles, "XmlFiles");
    ValueEnforcer.notEmptyNoNullValue (aTargets, "Targets");
    ValueEnforcer.notNull (aSettings, "Settings");

    final IForkExecutor aExecutor = m_aExecutorOverride != null ? m_aExecutorOverride : aSettings.isForkJvm ()
                                                                                                        ? new ProcessForkExecutor (aSettings)
                                                                                                        : new InProcessForkExecutor ();
    final ICommonsOrderedMap <BenchmarkTarget, ICommonsList <ForkResult>> aForks = new CommonsLinkedHashMap <> ();
    for (final BenchmarkTarget aTarget : aTargets)
      aForks.put (aTarget, new CommonsArrayList <> ());

    final int nForkCount = aSettings.getForks () * aTargets.size ();
    int nForkNumber = 0;
    for (int nRound = 0; nRound < aSettings.getForks (); ++nRound)
    {
      final ICommonsList <BenchmarkTarget> aOrder = new CommonsArrayList <> (aTargets);
      if (nRound % 2 == 1)
        aOrder.reverse ();
      for (final BenchmarkTarget aTarget : aOrder)
      {
        final ForkRequest aRequest = ForkRequest.create (aSchematronFile, aXmlFiles, aTarget, nRound, aSettings);
        nForkNumber++;
        if (aListener != null)
          aListener.onForkStart (aRequest, nForkNumber, nForkCount);
        final ForkResult aResult = aExecutor.execute (aRequest);
        aForks.get (aTarget).add (aResult);
        if (aListener != null)
          aListener.onForkEnd (aResult);
      }
    }

    final ICommonsList <TargetBenchmarkResult> aResults = new CommonsArrayList <> ();
    aForks.forEach ( (k, v) -> aResults.add (new TargetBenchmarkResult (k.getAsResultTarget (), v)));
    return new BenchmarkResult (aResults);
  }
}
