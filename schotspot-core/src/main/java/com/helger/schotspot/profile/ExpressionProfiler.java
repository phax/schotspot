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

import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.List;

import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.dom.DOMResult;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Document;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phoxtrot.xdm.IXdmNode;
import com.helger.phoxtrot.xdm.XdmParser;
import com.helger.phoxtrot.xslt.jaxp.PhoxtrotTransformer;
import com.helger.phoxtrot.xslt.jaxp.XdmSource;
import com.helger.schematron.ISchematronResource;
import com.helger.schematron.api.xslt.AbstractSchematronXSLTBasedResource;
import com.helger.schematron.api.xslt.ISchematronXSLTBasedProvider;
import com.helger.schematron.enginefactory.SchematronEngineResource;
import com.helger.schematron.purexslt.SchematronResourcePureXslt;
import com.helger.schotspot.model.BenchmarkTarget;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EXsltProcessor;
import com.helger.schotspot.result.model.DocumentProfile;
import com.helger.schotspot.result.model.ExpressionProfile;
import com.helger.schotspot.result.model.ProfileResult;
import com.helger.schotspot.schematron.SchematronModel;
import com.sun.management.ThreadMXBean;

/**
 * Measures the cost of every rule context, let and assert/report test of a Schematron on a set of
 * documents, and the cost of the work of the dispatch style itself. It runs the real pipeline: the
 * XSLT that ph-schematron generates for the {@link EDispatchStyle}, compiled and run by phoxtrot
 * exactly as in the benchmark target <code>style:phoxtrot</code>, with the expression tracing of
 * phoxtrot (see {@link ProfilingTraceListener}). {@link XsltProfileMapping} maps the trace back to
 * the Schematron; whatever belongs to no Schematron expression is reported as pipeline cost of the
 * style (document traversal, dispatch bookkeeping, SVRL output).
 * <p>
 * Per item it records evaluations, phoxtrot steps (deterministic), nanoseconds and allocated bytes,
 * each exclusive of the items evaluated within. The times include a part of the cost of the
 * tracing; the steps do not depend on it.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public final class ExpressionProfiler
{
  private final SchematronModel m_aModel;
  private final EDispatchStyle m_eStyle;
  private final ThreadMXBean m_aThreadBean;
  private ISchematronXSLTBasedProvider m_aProvider;
  private XsltProfileMapping m_aMapping;
  private ProfilingTraceListener m_aListener;
  private boolean m_bEmitEvents;

  /**
   * Constructor
   *
   * @param aModel
   *        The Schematron. May not be <code>null</code>.
   * @param eStyle
   *        The dispatch style to profile. May not be <code>null</code>.
   * @param bMeasureAllocation
   *        <code>true</code> to measure allocated bytes, if the JVM supports it.
   */
  public ExpressionProfiler (@NonNull final SchematronModel aModel,
                             @NonNull final EDispatchStyle eStyle,
                             final boolean bMeasureAllocation)
  {
    ValueEnforcer.notNull (aModel, "Model");
    ValueEnforcer.notNull (eStyle, "Style");

    m_aModel = aModel;
    m_eStyle = eStyle;

    ThreadMXBean aBean = null;
    if (bMeasureAllocation &&
        ManagementFactory.getThreadMXBean () instanceof final ThreadMXBean aSunBean &&
        aSunBean.isThreadAllocatedMemorySupported ())
    {
      if (!aSunBean.isThreadAllocatedMemoryEnabled ())
        aSunBean.setThreadAllocatedMemoryEnabled (true);
      aBean = aSunBean;
    }
    m_aThreadBean = aBean;
  }

  /**
   * @return The provider of the generated XSLT, or <code>null</code> if the Schematron is invalid.
   * @throws IllegalStateException
   *         If the resource is not XSLT based or the XSLT cannot be compiled
   */
  @Nullable
  private static ISchematronXSLTBasedProvider _getXsltProvider (@NonNull final ISchematronResource aResource,
                                                                @NonNull final BenchmarkTarget aTarget)
  {
    if (aResource instanceof final AbstractSchematronXSLTBasedResource <?> aXsltResource)
      return aXsltResource.getXSLTProvider ();

    if (aResource instanceof final SchematronResourcePureXslt aPureXsltResource)
      try
      {
        return aPureXsltResource.getOrCompileXSLTProvider ();
      }
      catch (final Exception ex)
      {
        throw new IllegalStateException ("The XSLT of " +
                                         aTarget.getDisplayName () +
                                         " cannot be created: " +
                                         ex.getMessage (),
                                         ex);
      }

    throw new IllegalStateException ("The resource of " +
                                     aTarget.getDisplayName () +
                                     " is not XSLT based (was " +
                                     aResource.getClass ().getName () +
                                     ")");
  }

  /**
   * Generate and compile the XSLT and build the mapping.
   *
   * @throws IllegalStateException
   *         If the Schematron cannot be prepared
   */
  private void _prepare ()
  {
    final BenchmarkTarget aTarget = new BenchmarkTarget (m_eStyle, EXsltProcessor.PHOXTROT);
    final SchematronEngineResource aEngineRes = aTarget.createEngineResource (m_aModel.getSchematronFile ());
    if (aEngineRes.hasAnyError ())
      throw new IllegalStateException (BenchmarkTarget.getErrorText (aEngineRes));

    final ISchematronXSLTBasedProvider aProvider = _getXsltProvider (aEngineRes.resource (), aTarget);
    if (aProvider == null || !aProvider.isValidSchematron ())
      throw new IllegalStateException ("The Schematron '" + m_aModel.getSchematronFile () + "' could not be prepared");

    final Document aXslt = aProvider.getXSLTDocument ();
    if (aXslt == null)
      throw new IllegalStateException ("ph-schematron provides no XSLT document for " + aTarget.getDisplayName ());

    m_aProvider = aProvider;
    m_aMapping = new XsltProfileMapping (aXslt, m_aModel, m_eStyle);
    m_aListener = new ProfilingTraceListener (m_aMapping, m_aThreadBean);
  }

  @NonNull
  private ICommonsList <ProfileAccumulator> _getAllAccs ()
  {
    final ICommonsList <ProfileAccumulator> ret = m_aMapping.getAllSchematronAccs ();
    ret.addAll (m_aListener.getAllPipelineAccs ());
    return ret;
  }

  private void _emitEvents (@NonNull final File aXmlFile)
  {
    final boolean bEnabled = m_bEmitEvents && new ExpressionEvaluationEvent ().isEnabled ();
    for (final ProfileAccumulator aAcc : _getAllAccs ())
    {
      if (bEnabled && aAcc.getDocEvaluations () > 0)
      {
        final ExpressionEvaluationEvent aEvent = new ExpressionEvaluationEvent ();
        aEvent.m_sStyle = m_eStyle.getID ();
        aEvent.m_sDocument = aXmlFile.getName ();
        aAcc.fillEvent (aEvent);
        aEvent.commit ();
      }
      aAcc.resetDocument ();
    }
  }

  /**
   * @return A new transformer of the compiled XSLT with the trace listener installed. Never
   *         <code>null</code>.
   * @throws IllegalStateException
   *         If it cannot be created or is no phoxtrot transformer
   */
  @NonNull
  private PhoxtrotTransformer _createTransformer ()
  {
    final Transformer aTransformer;
    try
    {
      aTransformer = m_aProvider.getXSLTTransformer ();
    }
    catch (final TransformerConfigurationException ex)
    {
      throw new IllegalStateException ("The transformer cannot be created: " + ex.getMessage (), ex);
    }
    if (!(aTransformer instanceof final PhoxtrotTransformer aPhoxtrotTransformer))
      throw new IllegalStateException ("The transformer is no PhoxtrotTransformer (was " +
                                       (aTransformer == null ? "null" : aTransformer.getClass ().getName ()) +
                                       ")");
    aPhoxtrotTransformer.setTraceListener (m_aListener);
    return aPhoxtrotTransformer;
  }

  @NonNull
  private DocumentProfile _profileDocument (@NonNull final File aXmlFile)
  {
    final IXdmNode aDoc;
    try
    {
      aDoc = new XdmParser ().parse (aXmlFile.toPath ());
    }
    catch (final Exception ex)
    {
      return new DocumentProfile (aXmlFile.getPath (), 0, 0, "Not parsable: " + ex.getMessage ());
    }

    final PhoxtrotTransformer aTransformer = _createTransformer ();
    String sError = null;
    m_aListener.startDocument ();
    final long nStart = System.nanoTime ();
    try
    {
      aTransformer.transform (new XdmSource (aDoc), new DOMResult ());
    }
    catch (final TransformerException | RuntimeException ex)
    {
      sError = ex.getMessage () != null ? ex.getMessage () : ex.getClass ().getName ();
    }
    final long nNanos = System.nanoTime () - nStart;

    _emitEvents (aXmlFile);
    return new DocumentProfile (aXmlFile.getPath (), nNanos, m_aListener.getDocumentSteps (), sError);
  }

  /**
   * @return Problems of mapping the generated XSLT back to the Schematron, for the notes of the
   *         run. Empty before {@link #profile(List, long, int)} ran. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllMappingNotes ()
  {
    return m_aMapping == null ? new CommonsArrayList <> () : m_aMapping.getAllNotes ();
  }

  /**
   * Profile the Schematron on documents.
   *
   * @param aXmlFiles
   *        The documents. May not be <code>null</code>.
   * @param nWarmupMillis
   *        The minimum duration of the warm-up passes over all documents before the measured
   *        rounds, so that the JIT has compiled the evaluation code and one-off costs (loading a
   *        document with <code>document ()</code>, compiling a regular expression) are not
   *        attributed to the expressions. At least one pass runs if &gt; 0. Must be &ge; 0.
   * @param nMeasuredRounds
   *        The number of measured rounds over all documents, &gt; 0. Times are the median over the
   *        rounds; steps and evaluations must be equal in all rounds.
   * @return The result. Never <code>null</code>.
   * @throws IllegalStateException
   *         If the Schematron cannot be prepared
   */
  @NonNull
  public ProfileResult profile (@NonNull final List <File> aXmlFiles,
                                final long nWarmupMillis,
                                final int nMeasuredRounds)
  {
    ValueEnforcer.notNull (aXmlFiles, "XmlFiles");
    ValueEnforcer.isGE0 (nWarmupMillis, "WarmupMillis");
    ValueEnforcer.isGT0 (nMeasuredRounds, "MeasuredRounds");
    if (m_aMapping == null)
      _prepare ();

    m_bEmitEvents = false;
    if (nWarmupMillis > 0)
    {
      final long nEnd = System.nanoTime () + nWarmupMillis * 1_000_000L;
      do
      {
        for (final File aXmlFile : aXmlFiles)
          _profileDocument (aXmlFile);
      } while (System.nanoTime () < nEnd);
    }
    for (final ProfileAccumulator aAcc : _getAllAccs ())
      aAcc.resetAll ();
    m_aListener.setFinishedRounds (0);

    m_bEmitEvents = true;
    ICommonsList <DocumentProfile> aDocuments = null;
    for (int nRound = 0; nRound < nMeasuredRounds; ++nRound)
    {
      aDocuments = new CommonsArrayList <> ();
      for (final File aXmlFile : aXmlFiles)
        aDocuments.add (_profileDocument (aXmlFile));
      for (final ProfileAccumulator aAcc : _getAllAccs ())
        aAcc.endRound ();
      m_aListener.setFinishedRounds (nRound + 1);
    }
    m_bEmitEvents = false;

    final ICommonsList <ExpressionProfile> aProfiles = new CommonsArrayList <> ();
    for (final ProfileAccumulator aAcc : _getAllAccs ())
      aProfiles.add (aAcc.getAsProfile (m_aThreadBean != null));
    return new ProfileResult (m_eStyle.getAsResultStyle (),
                              nMeasuredRounds,
                              m_aThreadBean != null,
                              aProfiles,
                              aDocuments);
  }
}
