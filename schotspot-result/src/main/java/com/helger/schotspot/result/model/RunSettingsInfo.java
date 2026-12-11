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
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;

/**
 * The settings a run used, as plain data, so that they are part of the result and two runs can be
 * checked for comparability.
 *
 * @param styleIDs
 *        The IDs of the dispatch styles. Never <code>null</code>.
 * @param processorIDs
 *        The IDs of the XSLT processors. Never <code>null</code>.
 * @param quick
 *        <code>true</code> if the quick presets were used.
 * @param benchmarkEnabled
 *        <code>true</code> if the benchmark ran.
 * @param profileEnabled
 *        <code>true</code> if the profile ran.
 * @param forks
 *        Forks per target.
 * @param warmupIterations
 *        Minimum warm-up iterations.
 * @param maxWarmupIterations
 *        Maximum warm-up iterations.
 * @param measurementIterations
 *        Measured iterations per fork.
 * @param iterationMillis
 *        Minimum duration of an iteration.
 * @param steadyStateThreshold
 *        Steady state threshold.
 * @param gcBetweenIterations
 *        Garbage collection before each measured iteration.
 * @param forkJvm
 *        <code>true</code> if every fork ran in a new JVM.
 * @param profileWarmupMillis
 *        Minimum warm-up of the profile.
 * @param profileRounds
 *        Measured rounds of the profile.
 * @author Philip Helger
 */
public record RunSettingsInfo (@NonNull ICommonsList <String> styleIDs,
                               @NonNull ICommonsList <String> processorIDs,
                               boolean quick,
                               boolean benchmarkEnabled,
                               boolean profileEnabled,
                               int forks,
                               int warmupIterations,
                               int maxWarmupIterations,
                               int measurementIterations,
                               long iterationMillis,
                               double steadyStateThreshold,
                               boolean gcBetweenIterations,
                               boolean forkJvm,
                               long profileWarmupMillis,
                               int profileRounds)
{
  public RunSettingsInfo
  {
    ValueEnforcer.notNull (styleIDs, "StyleIDs");
    ValueEnforcer.notNull (processorIDs, "ProcessorIDs");
    styleIDs = new CommonsArrayList <> (styleIDs);
    processorIDs = new CommonsArrayList <> (processorIDs);
  }
}
