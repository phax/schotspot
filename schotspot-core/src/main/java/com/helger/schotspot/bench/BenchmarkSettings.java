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

import java.util.List;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;

/**
 * The settings of the end-to-end benchmark. The protocol follows the usual practice of JVM
 * benchmarks: every target runs in fresh JVMs (forks), the Schematron is compiled once per fork,
 * then time-based warm-up iterations run until the times are steady (or a maximum is reached),
 * then the measured iterations. An iteration repeats passes over all documents until it took at
 * least {@link #getIterationMillis()}; its value is the time of one pass.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public final class BenchmarkSettings
{
  /** Default number of forks per target */
  public static final int DEFAULT_FORKS = 3;
  /** Default minimum number of warm-up iterations */
  public static final int DEFAULT_WARMUP_ITERATIONS = 5;
  /** Default maximum number of warm-up iterations */
  public static final int DEFAULT_MAX_WARMUP_ITERATIONS = 20;
  /** Default number of measured iterations per fork */
  public static final int DEFAULT_MEASUREMENT_ITERATIONS = 10;
  /** Default minimum duration of one iteration */
  public static final long DEFAULT_ITERATION_MILLIS = 1000;
  /**
   * Default steady state threshold: the warm-up ends when the last {@link #STEADY_STATE_WINDOW}
   * iterations differ by at most this fraction of their median, and their median differs by at most
   * this fraction from the median of the window before (no trend)
   */
  public static final double DEFAULT_STEADY_STATE_THRESHOLD = 0.05;
  /** The number of warm-up iterations the steady state check looks at */
  public static final int STEADY_STATE_WINDOW = 3;
  /** Default timeout of one fork */
  public static final int DEFAULT_FORK_TIMEOUT_MINUTES = 60;

  private int m_nForks = DEFAULT_FORKS;
  private int m_nWarmupIterations = DEFAULT_WARMUP_ITERATIONS;
  private int m_nMaxWarmupIterations = DEFAULT_MAX_WARMUP_ITERATIONS;
  private int m_nMeasurementIterations = DEFAULT_MEASUREMENT_ITERATIONS;
  private long m_nIterationMillis = DEFAULT_ITERATION_MILLIS;
  private double m_dSteadyStateThreshold = DEFAULT_STEADY_STATE_THRESHOLD;
  private boolean m_bGcBetweenIterations = true;
  private boolean m_bForkJvm = true;
  private int m_nForkTimeoutMinutes = DEFAULT_FORK_TIMEOUT_MINUTES;
  private int m_nHeapMB = 0;
  private final ICommonsList <String> m_aJvmArgs = new CommonsArrayList <> ();

  public BenchmarkSettings ()
  {}

  /**
   * @return The number of forks (fresh JVMs) per target, &gt; 0. Default {@value #DEFAULT_FORKS}.
   */
  public int getForks ()
  {
    return m_nForks;
  }

  @NonNull
  public BenchmarkSettings setForks (final int nForks)
  {
    ValueEnforcer.isGT0 (nForks, "Forks");
    m_nForks = nForks;
    return this;
  }

  /**
   * @return The minimum number of warm-up iterations, &ge; 0. Default
   *         {@value #DEFAULT_WARMUP_ITERATIONS}.
   */
  public int getWarmupIterations ()
  {
    return m_nWarmupIterations;
  }

  @NonNull
  public BenchmarkSettings setWarmupIterations (final int nWarmupIterations)
  {
    ValueEnforcer.isGE0 (nWarmupIterations, "WarmupIterations");
    m_nWarmupIterations = nWarmupIterations;
    return this;
  }

  /**
   * @return The maximum number of warm-up iterations if the times are not steady. Never less than
   *         {@link #getWarmupIterations()}. Default {@value #DEFAULT_MAX_WARMUP_ITERATIONS}.
   */
  public int getMaxWarmupIterations ()
  {
    return Math.max (m_nWarmupIterations, m_nMaxWarmupIterations);
  }

  @NonNull
  public BenchmarkSettings setMaxWarmupIterations (final int nMaxWarmupIterations)
  {
    ValueEnforcer.isGE0 (nMaxWarmupIterations, "MaxWarmupIterations");
    m_nMaxWarmupIterations = nMaxWarmupIterations;
    return this;
  }

  /**
   * @return The number of measured iterations per fork, &gt; 0. Default
   *         {@value #DEFAULT_MEASUREMENT_ITERATIONS}.
   */
  public int getMeasurementIterations ()
  {
    return m_nMeasurementIterations;
  }

  @NonNull
  public BenchmarkSettings setMeasurementIterations (final int nMeasurementIterations)
  {
    ValueEnforcer.isGT0 (nMeasurementIterations, "MeasurementIterations");
    m_nMeasurementIterations = nMeasurementIterations;
    return this;
  }

  /**
   * @return The minimum duration of one iteration in milliseconds, &gt; 0. Default
   *         {@value #DEFAULT_ITERATION_MILLIS}.
   */
  public long getIterationMillis ()
  {
    return m_nIterationMillis;
  }

  @NonNull
  public BenchmarkSettings setIterationMillis (final long nIterationMillis)
  {
    ValueEnforcer.isGT0 (nIterationMillis, "IterationMillis");
    m_nIterationMillis = nIterationMillis;
    return this;
  }

  /**
   * @return The steady state threshold, &ge; 0. Default {@value #DEFAULT_STEADY_STATE_THRESHOLD}.
   */
  public double getSteadyStateThreshold ()
  {
    return m_dSteadyStateThreshold;
  }

  @NonNull
  public BenchmarkSettings setSteadyStateThreshold (final double dSteadyStateThreshold)
  {
    ValueEnforcer.isTrue (dSteadyStateThreshold >= 0, "SteadyStateThreshold must be >= 0");
    m_dSteadyStateThreshold = dSteadyStateThreshold;
    return this;
  }

  /**
   * @return <code>true</code> to run a garbage collection before every iteration (warm-up and
   *         measured), so that garbage of one iteration is not collected in the next. Default
   *         <code>true</code>.
   */
  public boolean isGcBetweenIterations ()
  {
    return m_bGcBetweenIterations;
  }

  @NonNull
  public BenchmarkSettings setGcBetweenIterations (final boolean bGcBetweenIterations)
  {
    m_bGcBetweenIterations = bGcBetweenIterations;
    return this;
  }

  /**
   * @return <code>true</code> to run every fork in a new JVM (the default and the only setting
   *         that gives comparable numbers), <code>false</code> to run them in this JVM (for tests
   *         and debugging only).
   */
  public boolean isForkJvm ()
  {
    return m_bForkJvm;
  }

  @NonNull
  public BenchmarkSettings setForkJvm (final boolean bForkJvm)
  {
    m_bForkJvm = bForkJvm;
    return this;
  }

  /**
   * @return The timeout of one forked JVM in minutes, &gt; 0. Default
   *         {@value #DEFAULT_FORK_TIMEOUT_MINUTES}.
   */
  public int getForkTimeoutMinutes ()
  {
    return m_nForkTimeoutMinutes;
  }

  @NonNull
  public BenchmarkSettings setForkTimeoutMinutes (final int nForkTimeoutMinutes)
  {
    ValueEnforcer.isGT0 (nForkTimeoutMinutes, "ForkTimeoutMinutes");
    m_nForkTimeoutMinutes = nForkTimeoutMinutes;
    return this;
  }

  /**
   * @return The heap of a forked JVM in MB (used for both <code>-Xms</code> and <code>-Xmx</code>),
   *         or <code>0</code> for the maximum heap of this JVM. Default <code>0</code>.
   */
  public int getHeapMB ()
  {
    return m_nHeapMB;
  }

  @NonNull
  public BenchmarkSettings setHeapMB (final int nHeapMB)
  {
    ValueEnforcer.isGE0 (nHeapMB, "HeapMB");
    m_nHeapMB = nHeapMB;
    return this;
  }

  /**
   * @return The effective heap of a forked JVM in MB. Always &gt; 0.
   */
  public int getEffectiveHeapMB ()
  {
    return m_nHeapMB > 0 ? m_nHeapMB : (int) Math.max (64, Runtime.getRuntime ().maxMemory () / (1024 * 1024));
  }

  /**
   * @return Additional arguments of a forked JVM. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllJvmArgs ()
  {
    return m_aJvmArgs.getClone ();
  }

  @NonNull
  public BenchmarkSettings setJvmArgs (@NonNull final List <String> aJvmArgs)
  {
    ValueEnforcer.notNullNoNullValue (aJvmArgs, "JvmArgs");
    m_aJvmArgs.setAll (aJvmArgs);
    return this;
  }

  /**
   * @return A copy of these settings. Never <code>null</code>.
   */
  @NonNull
  public BenchmarkSettings getClone ()
  {
    return new BenchmarkSettings ().setForks (m_nForks)
                                   .setWarmupIterations (m_nWarmupIterations)
                                   .setMaxWarmupIterations (m_nMaxWarmupIterations)
                                   .setMeasurementIterations (m_nMeasurementIterations)
                                   .setIterationMillis (m_nIterationMillis)
                                   .setSteadyStateThreshold (m_dSteadyStateThreshold)
                                   .setGcBetweenIterations (m_bGcBetweenIterations)
                                   .setForkJvm (m_bForkJvm)
                                   .setForkTimeoutMinutes (m_nForkTimeoutMinutes)
                                   .setHeapMB (m_nHeapMB)
                                   .setJvmArgs (m_aJvmArgs);
  }

  /**
   * @return The default settings: 3 forks, 5 to 20 warm-up iterations, 10 measured iterations of at
   *         least 1 s each. Never <code>null</code>.
   */
  @NonNull
  public static BenchmarkSettings createDefault ()
  {
    return new BenchmarkSettings ();
  }

  /**
   * @return Settings for a quick overview: 1 fork, 2 to 4 warm-up iterations, 5 measured
   *         iterations of at least 0.5 s each. The numbers are less reliable. Never
   *         <code>null</code>.
   */
  @NonNull
  public static BenchmarkSettings createQuick ()
  {
    return new BenchmarkSettings ().setForks (1)
                                   .setWarmupIterations (2)
                                   .setMaxWarmupIterations (4)
                                   .setMeasurementIterations (5)
                                   .setIterationMillis (500);
  }
}
