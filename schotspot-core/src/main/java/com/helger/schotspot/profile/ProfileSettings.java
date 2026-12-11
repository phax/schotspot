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
package com.helger.schotspot.profile;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;

/**
 * The settings of the per-expression profile.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public final class ProfileSettings
{
  /** Default minimum warm-up duration */
  public static final long DEFAULT_WARMUP_MILLIS = 5000;
  /** Default number of measured rounds */
  public static final int DEFAULT_MEASURED_ROUNDS = 3;

  private long m_nWarmupMillis = DEFAULT_WARMUP_MILLIS;
  private int m_nMeasuredRounds = DEFAULT_MEASURED_ROUNDS;
  private boolean m_bMeasureAllocation = true;

  public ProfileSettings ()
  {}

  /**
   * @return The minimum duration of the warm-up passes in milliseconds, &ge; 0. Default
   *         {@value #DEFAULT_WARMUP_MILLIS}.
   */
  public long getWarmupMillis ()
  {
    return m_nWarmupMillis;
  }

  @NonNull
  public ProfileSettings setWarmupMillis (final long nWarmupMillis)
  {
    ValueEnforcer.isGE0 (nWarmupMillis, "WarmupMillis");
    m_nWarmupMillis = nWarmupMillis;
    return this;
  }

  /**
   * @return The number of measured rounds, &gt; 0. Default {@value #DEFAULT_MEASURED_ROUNDS}.
   */
  public int getMeasuredRounds ()
  {
    return m_nMeasuredRounds;
  }

  @NonNull
  public ProfileSettings setMeasuredRounds (final int nMeasuredRounds)
  {
    ValueEnforcer.isGT0 (nMeasuredRounds, "MeasuredRounds");
    m_nMeasuredRounds = nMeasuredRounds;
    return this;
  }

  /**
   * @return <code>true</code> to measure the allocated bytes per expression. Default
   *         <code>true</code>.
   */
  public boolean isMeasureAllocation ()
  {
    return m_bMeasureAllocation;
  }

  @NonNull
  public ProfileSettings setMeasureAllocation (final boolean bMeasureAllocation)
  {
    m_bMeasureAllocation = bMeasureAllocation;
    return this;
  }

  /**
   * @return A copy of these settings. Never <code>null</code>.
   */
  @NonNull
  public ProfileSettings getClone ()
  {
    return new ProfileSettings ().setWarmupMillis (m_nWarmupMillis)
                                 .setMeasuredRounds (m_nMeasuredRounds)
                                 .setMeasureAllocation (m_bMeasureAllocation);
  }

  /**
   * @return The default settings: 5 s warm-up, 3 measured rounds. Never <code>null</code>.
   */
  @NonNull
  public static ProfileSettings createDefault ()
  {
    return new ProfileSettings ();
  }

  /**
   * @return Settings for a quick overview: 1 s warm-up, 1 measured round. Never <code>null</code>.
   */
  @NonNull
  public static ProfileSettings createQuick ()
  {
    return new ProfileSettings ().setWarmupMillis (1000).setMeasuredRounds (1);
  }
}
