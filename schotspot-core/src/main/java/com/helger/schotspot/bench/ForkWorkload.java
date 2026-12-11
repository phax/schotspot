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
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.w3c.dom.Document;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.IError;
import com.helger.io.resource.FileSystemResource;
import com.helger.io.resource.IReadableResource;
import com.helger.schematron.ISchematronResource;
import com.helger.schematron.api.xslt.processor.ISchematronXsltProcessor;
import com.helger.schematron.enginefactory.SchematronEngineFactory;
import com.helger.schematron.enginefactory.SchematronEngineResource;
import com.helger.schematron.enginefactory.SchematronEngineSettings;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.result.model.ForkResult;
import com.helger.schotspot.result.model.IterationResult;
import com.helger.schotspot.result.model.ResultTarget;
import com.helger.schotspot.result.model.SvrlSummary;
import com.helger.schotspot.svrl.SvrlSummaryCreator;
import com.sun.management.ThreadMXBean;

/**
 * The measurement that runs inside one fork: prepare the Schematron once, validate every document
 * once (cold, with the output recorded), warm up until the times are steady, measure, and finally
 * validate once more to check that the output did not change.
 * <p>
 * The measured unit is a pass: every document validated once, read from its file (so XML parsing by
 * the processor is part of the time, as in real use). Allocation is summed over all threads of the
 * JVM, because phoxtrot transforms on worker threads.
 *
 * @author Philip Helger
 */
@Immutable
public final class ForkWorkload
{
  // The last validation result
  @SuppressWarnings ("unused")
  private static volatile Object s_aSink;

  private ForkWorkload ()
  {}

  private static long _getAllocatedBytesOfAllThreads ()
  {
    if (ManagementFactory.getThreadMXBean () instanceof final ThreadMXBean aBean &&
        aBean.isThreadAllocatedMemorySupported () &&
        aBean.isThreadAllocatedMemoryEnabled ())
    {
      long ret = 0;
      for (final long nBytes : aBean.getThreadAllocatedBytes (aBean.getAllThreadIds ()))
        if (nBytes > 0)
          ret += nBytes;
      return ret;
    }
    return -1;
  }

  /**
   * @return Two values: total collection count and total collection time in ms of all collectors.
   */
  private static long @NonNull [] _getGcTotals ()
  {
    long nCount = 0;
    long nMillis = 0;
    for (final GarbageCollectorMXBean aBean : ManagementFactory.getGarbageCollectorMXBeans ())
    {
      nCount += Math.max (0, aBean.getCollectionCount ());
      nMillis += Math.max (0, aBean.getCollectionTime ());
    }
    return new long [] { nCount, nMillis };
  }

  @NonNull
  private static String _getErrorText (@NonNull final SchematronEngineResource aEngineRes)
  {
    final IError aFirst = aEngineRes.errors ().findFirst (IError::isError);
    return aFirst != null ? aFirst.getAsString (Locale.ROOT) : "The Schematron could not be prepared";
  }

  @NonNull
  private static SchematronEngineResource _createEngineResource (@NonNull final File aSchematronFile,
                                                                 @NonNull final BenchmarkTarget aTarget)
  {
    final ISchematronXsltProcessor aProcessor = SchematronEngineFactory.getXsltProcessor (aTarget.style ().getEngine (),
                                                                                          aTarget.processor ()
                                                                                                 .getID ());
    return SchematronEngineFactory.createResource (aSchematronFile,
                                                   new SchematronEngineSettings ().setEngine (aTarget.style ()
                                                                                                     .getEngine ())
                                                                                  .setXsltProcessor (aProcessor));
  }

  /**
   * Validate one document and summarise the output.
   */
  @NonNull
  private static SvrlSummary _validateAndSummarise (@NonNull final ISchematronResource aResource,
                                                    @NonNull final IReadableResource aXml)
  {
    try
    {
      final Document aSVRL = aResource.applySchematronValidation (aXml);
      if (aSVRL == null)
        return SvrlSummary.createError ("No SVRL was created");
      return SvrlSummaryCreator.create (aSVRL);
    }
    catch (final Exception ex)
    {
      return SvrlSummary.createError (ex.getClass ().getName () + ": " + ex.getMessage ());
    }
  }

  /**
   * One pass over all documents. A validation that throws or creates no SVRL is a legitimate
   * outcome (the first pass recorded it) and is timed like a successful one.
   */
  private static void _pass (@NonNull final ISchematronResource aResource,
                             @NonNull final List <IReadableResource> aXmls,
                             final long @NonNull [] aDocNanos)
  {
    for (int i = 0; i < aXmls.size (); ++i)
    {
      final long nStart = System.nanoTime ();
      try
      {
        // Keep the result reachable, so that no part of the work can be optimised away
        s_aSink = aResource.applySchematronValidation (aXmls.get (i));
      }
      catch (final Exception ex)
      {
        // Recorded in the first pass
      }
      aDocNanos[i] += System.nanoTime () - nStart;
    }
  }

  /**
   * Run passes until the minimum iteration time is reached.
   */
  @NonNull
  private static IterationResult _iteration (@NonNull final ISchematronResource aResource,
                                             @NonNull final List <IReadableResource> aXmls,
                                             final long nMinNanos)
  {
    final long [] aDocNanos = new long [aXmls.size ()];
    final long [] aGc0 = _getGcTotals ();
    final long nAlloc0 = _getAllocatedBytesOfAllThreads ();
    final long nStart = System.nanoTime ();
    int nPasses = 0;
    long nElapsed;
    do
    {
      _pass (aResource, aXmls, aDocNanos);
      nPasses++;
      nElapsed = System.nanoTime () - nStart;
    } while (nElapsed < nMinNanos);
    final long nAlloc1 = _getAllocatedBytesOfAllThreads ();
    final long [] aGc1 = _getGcTotals ();
    for (int i = 0; i < aDocNanos.length; ++i)
      aDocNanos[i] /= nPasses;
    return new IterationResult (nPasses,
                                nElapsed / nPasses,
                                nAlloc0 < 0 || nAlloc1 < 0 ? -1 : (nAlloc1 - nAlloc0) / nPasses,
                                aGc1[0] - aGc0[0],
                                aGc1[1] - aGc0[1],
                                aDocNanos);
  }

  private static long _median (@NonNull final List <IterationResult> aIterations, final int nFrom, final int nTo)
  {
    final long [] aValues = new long [nTo - nFrom];
    for (int i = nFrom; i < nTo; ++i)
      aValues[i - nFrom] = aIterations.get (i).nanosPerPass ();
    Arrays.sort (aValues);
    return aValues[aValues.length / 2];
  }

  /**
   * The steady state check of the warm-up. Two conditions, each relative to the median of the last
   * {@link BenchmarkSettings#STEADY_STATE_WINDOW} iterations:
   * <ol>
   * <li>spread: the last window differs by at most the threshold, and</li>
   * <li>trend: if there are enough iterations, the median of the last window differs by at most the
   * threshold from the median of the window before (a slow drift, e.g. of ongoing JIT compilation,
   * passes the spread check but not this one).</li>
   * </ol>
   *
   * @param aIterations
   *        The warm-up iterations so far. May not be <code>null</code>.
   * @param dThreshold
   *        The threshold.
   * @return <code>true</code> if the iterations are steady. Never with less than two iterations.
   */
  static boolean isSteady (@NonNull final List <IterationResult> aIterations, final double dThreshold)
  {
    final int nSize = aIterations.size ();
    final int nWindow = Math.min (BenchmarkSettings.STEADY_STATE_WINDOW, nSize);
    if (nWindow < 2)
      return false;
    long nMin = Long.MAX_VALUE;
    long nMax = Long.MIN_VALUE;
    for (int i = nSize - nWindow; i < nSize; ++i)
    {
      nMin = Math.min (nMin, aIterations.get (i).nanosPerPass ());
      nMax = Math.max (nMax, aIterations.get (i).nanosPerPass ());
    }
    final long nMedian = _median (aIterations, nSize - nWindow, nSize);
    if (nMedian <= 0)
      return true;
    if ((nMax - nMin) / (double) nMedian > dThreshold)
      return false;
    if (nSize >= 2 * BenchmarkSettings.STEADY_STATE_WINDOW)
    {
      final long nPrevious = _median (aIterations, nSize - 2 * nWindow, nSize - nWindow);
      if (Math.abs (nPrevious - nMedian) / (double) nMedian > dThreshold)
        return false;
    }
    return true;
  }

  /**
   * Validate every document once in this JVM, without any measurement - the reference output for
   * the fidelity check of the profiler when no benchmark ran.
   *
   * @param aSchematronFile
   *        The Schematron. May not be <code>null</code>.
   * @param aXmlFiles
   *        The documents. May not be <code>null</code>.
   * @param aTarget
   *        The target. May not be <code>null</code>.
   * @return The output per document. Never <code>null</code>.
   * @throws IllegalStateException
   *         If the Schematron cannot be prepared
   */
  @NonNull
  public static ICommonsList <SvrlSummary> validateOnce (@NonNull final File aSchematronFile,
                                                         @NonNull final List <File> aXmlFiles,
                                                         @NonNull final BenchmarkTarget aTarget)
  {
    ValueEnforcer.notNull (aSchematronFile, "SchematronFile");
    ValueEnforcer.notNull (aXmlFiles, "XmlFiles");
    ValueEnforcer.notNull (aTarget, "Target");
    final SchematronEngineResource aEngineRes = _createEngineResource (aSchematronFile, aTarget);
    if (aEngineRes.hasAnyError ())
      throw new IllegalStateException (_getErrorText (aEngineRes));
    if (!aEngineRes.resource ().isValidSchematron ())
      throw new IllegalStateException ("The Schematron '" + aSchematronFile + "' could not be prepared");
    final ICommonsList <SvrlSummary> ret = new CommonsArrayList <> ();
    for (final File aFile : aXmlFiles)
      ret.add (_validateAndSummarise (aEngineRes.resource (), new FileSystemResource (aFile)));
    return ret;
  }

  /**
   * Run the measurement of one fork in this JVM.
   *
   * @param aRequest
   *        The request. May not be <code>null</code>.
   * @return The result; failures are returned as error result. Never <code>null</code>.
   */
  @NonNull
  public static ForkResult run (@NonNull final ForkRequest aRequest)
  {
    ValueEnforcer.notNull (aRequest, "Request");

    final BenchmarkTarget aTarget = aRequest.target ();
    final ResultTarget aResultTarget = aTarget.getAsResultTarget ();
    final int nForkIndex = aRequest.forkIndex ();

    if (ManagementFactory.getThreadMXBean () instanceof final ThreadMXBean aBean &&
        aBean.isThreadAllocatedMemorySupported () &&
        !aBean.isThreadAllocatedMemoryEnabled ())
      aBean.setThreadAllocatedMemoryEnabled (true);

    final ICommonsList <IReadableResource> aXmls = new CommonsArrayList <> ();
    for (final File aFile : aRequest.xmlFiles ())
      aXmls.add (new FileSystemResource (aFile));

    // Setup: Schematron to XSLT and compilation
    final long nSetupStart = System.nanoTime ();
    final SchematronEngineResource aEngineRes;
    try
    {
      aEngineRes = _createEngineResource (aRequest.schematronFile (), aTarget);
    }
    catch (final RuntimeException ex)
    {
      return ForkResult.createError (aResultTarget,
                                     nForkIndex,
                                     System.nanoTime () - nSetupStart,
                                     ex.getClass ().getName () + ": " + ex.getMessage ());
    }
    final long nSetupNanos = System.nanoTime () - nSetupStart;
    if (aEngineRes.hasAnyError ())
      return ForkResult.createError (aResultTarget, nForkIndex, nSetupNanos, _getErrorText (aEngineRes));

    final ISchematronResource aResource = aEngineRes.resource ();
    // A missing or unreadable Schematron is not always reported as error by the engine factory
    if (!aResource.isValidSchematron ())
      return ForkResult.createError (aResultTarget,
                                     nForkIndex,
                                     nSetupNanos,
                                     "The Schematron '" + aRequest.schematronFile () + "' could not be prepared");

    try
    {
      // Cold first pass, with the output recorded
      final ICommonsList <SvrlSummary> aFirstOutputs = new CommonsArrayList <> ();
      final long nFirstStart = System.nanoTime ();
      for (final IReadableResource aXml : aXmls)
        aFirstOutputs.add (_validateAndSummarise (aResource, aXml));
      final long nFirstPassNanos = System.nanoTime () - nFirstStart;

      final long nIterationNanos = aRequest.iterationMillis () * 1_000_000L;

      // Warm-up until steady
      final ICommonsList <IterationResult> aWarmup = new CommonsArrayList <> ();
      boolean bSteady = false;
      while (aWarmup.size () < aRequest.maxWarmupIterations ())
      {
        // Same conditions as the measured iterations, so that the steady state check sees them
        if (aRequest.gcBetweenIterations ())
          System.gc ();
        aWarmup.add (_iteration (aResource, aXmls, nIterationNanos));
        if (aWarmup.size () >= aRequest.warmupIterations ())
        {
          bSteady = isSteady (aWarmup, aRequest.steadyStateThreshold ());
          if (bSteady)
            break;
        }
      }

      // Measurement
      final ICommonsList <IterationResult> aIterations = new CommonsArrayList <> ();
      for (int i = 0; i < aRequest.measurementIterations (); ++i)
      {
        if (aRequest.gcBetweenIterations ())
          System.gc ();
        aIterations.add (_iteration (aResource, aXmls, nIterationNanos));
      }

      // The output must not have changed
      boolean bStable = true;
      for (int i = 0; i < aXmls.size (); ++i)
      {
        final SvrlSummary aLast = _validateAndSummarise (aResource, aXmls.get (i));
        final SvrlSummary aFirst = aFirstOutputs.get (i);
        if (!aLast.resultIDs ().equals (aFirst.resultIDs ()) ||
            (aFirst.digest () == null ? aLast.digest () != null : !aFirst.digest ().equals (aLast.digest ())))
          bStable = false;
      }

      return new ForkResult (aResultTarget,
                             nForkIndex,
                             null,
                             nSetupNanos,
                             nFirstPassNanos,
                             aWarmup,
                             bSteady,
                             aIterations,
                             aFirstOutputs,
                             bStable);
    }
    catch (final RuntimeException ex)
    {
      return ForkResult.createError (aResultTarget,
                                     nForkIndex,
                                     nSetupNanos,
                                     ex.getClass ().getName () + ": " + ex.getMessage ());
    }
  }
}
