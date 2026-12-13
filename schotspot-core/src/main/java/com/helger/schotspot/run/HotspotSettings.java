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

import java.util.List;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.bench.BenchmarkSettings;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.profile.ProfileSettings;
import com.helger.schotspot.result.model.RunSettingsInfo;

/**
 * All settings of one run: which dispatch styles and processors are measured, whether the
 * end-to-end benchmark and the per-expression profile run, and their settings.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public final class HotspotSettings
{
  private final ICommonsList <EDispatchStyle> m_aStyles = EDispatchStyle.getAllDefault ();
  private final ICommonsList <EXsltProcessor> m_aProcessors = new CommonsArrayList <> (EXsltProcessor.values ());
  private boolean m_bBenchmarkEnabled = true;
  private boolean m_bProfileEnabled = true;
  private boolean m_bQuick = false;
  private BenchmarkSettings m_aBenchmarkSettings = BenchmarkSettings.createDefault ();
  private ProfileSettings m_aProfileSettings = ProfileSettings.createDefault ();

  public HotspotSettings ()
  {}

  /**
   * @return The dispatch styles to measure. Never <code>null</code> nor empty. Default:
   *         {@link EDispatchStyle#getAllDefault()} (ISO skeleton and SchXslt2).
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <EDispatchStyle> getAllStyles ()
  {
    return m_aStyles.getClone ();
  }

  @NonNull
  public HotspotSettings setStyles (@NonNull final List <EDispatchStyle> aStyles)
  {
    ValueEnforcer.notEmptyNoNullValue (aStyles, "Styles");
    // Keep the order of the enum and drop duplicates
    m_aStyles.setAll (new CommonsArrayList <> (EDispatchStyle.values ()).getAll (aStyles::contains));
    return this;
  }

  /**
   * @return The XSLT processors to measure. Never <code>null</code> nor empty. Default: all.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <EXsltProcessor> getAllProcessors ()
  {
    return m_aProcessors.getClone ();
  }

  @NonNull
  public HotspotSettings setProcessors (@NonNull final List <EXsltProcessor> aProcessors)
  {
    ValueEnforcer.notEmptyNoNullValue (aProcessors, "Processors");
    m_aProcessors.setAll (new CommonsArrayList <> (EXsltProcessor.values ()).getAll (aProcessors::contains));
    return this;
  }

  /**
   * @return <code>true</code> if the end-to-end benchmark runs. Default <code>true</code>.
   */
  public boolean isBenchmarkEnabled ()
  {
    return m_bBenchmarkEnabled;
  }

  @NonNull
  public HotspotSettings setBenchmarkEnabled (final boolean bBenchmarkEnabled)
  {
    m_bBenchmarkEnabled = bBenchmarkEnabled;
    return this;
  }

  /**
   * @return <code>true</code> if the per-expression profile runs. Default <code>true</code>.
   */
  public boolean isProfileEnabled ()
  {
    return m_bProfileEnabled;
  }

  @NonNull
  public HotspotSettings setProfileEnabled (final boolean bProfileEnabled)
  {
    m_bProfileEnabled = bProfileEnabled;
    return this;
  }

  /**
   * @return <code>true</code> if the quick presets are used. Only informational - recorded in the
   *         result, so that quick runs are not compared with full runs by mistake.
   */
  public boolean isQuick ()
  {
    return m_bQuick;
  }

  /**
   * Switch to the quick presets of the benchmark and the profile, or back to the defaults. Call it
   * before changing individual settings.
   *
   * @param bQuick
   *        <code>true</code> for the quick presets.
   * @return this for chaining
   */
  @NonNull
  public HotspotSettings setQuick (final boolean bQuick)
  {
    m_bQuick = bQuick;
    m_aBenchmarkSettings = bQuick ? BenchmarkSettings.createQuick () : BenchmarkSettings.createDefault ();
    m_aProfileSettings = bQuick ? ProfileSettings.createQuick () : ProfileSettings.createDefault ();
    return this;
  }

  /**
   * @return These settings as plain data for the result. Never <code>null</code>.
   */
  @NonNull
  public RunSettingsInfo getAsRunSettingsInfo ()
  {
    return new RunSettingsInfo (m_aStyles.getAllMapped (EDispatchStyle::getID),
                                m_aProcessors.getAllMapped (EXsltProcessor::getID),
                                m_bQuick,
                                m_bBenchmarkEnabled,
                                m_bProfileEnabled,
                                m_aBenchmarkSettings.getForks (),
                                m_aBenchmarkSettings.getWarmupIterations (),
                                m_aBenchmarkSettings.getMaxWarmupIterations (),
                                m_aBenchmarkSettings.getMeasurementIterations (),
                                m_aBenchmarkSettings.getIterationMillis (),
                                m_aBenchmarkSettings.getSteadyStateThreshold (),
                                m_aBenchmarkSettings.isGcBetweenIterations (),
                                m_aBenchmarkSettings.isForkJvm (),
                                m_aProfileSettings.getWarmupMillis (),
                                m_aProfileSettings.getMeasuredRounds ());
  }

  /**
   * @return The benchmark settings (mutable). Never <code>null</code>.
   */
  @NonNull
  public BenchmarkSettings benchmarkSettings ()
  {
    return m_aBenchmarkSettings;
  }

  /**
   * @return The profile settings (mutable). Never <code>null</code>.
   */
  @NonNull
  public ProfileSettings profileSettings ()
  {
    return m_aProfileSettings;
  }
}
