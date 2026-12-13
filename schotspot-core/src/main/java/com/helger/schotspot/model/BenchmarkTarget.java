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
package com.helger.schotspot.model;

import java.io.File;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.IError;
import com.helger.schematron.api.xslt.processor.ISchematronXsltProcessor;
import com.helger.schematron.enginefactory.SchematronEngineFactory;
import com.helger.schematron.enginefactory.SchematronEngineResource;
import com.helger.schematron.enginefactory.SchematronEngineSettings;
import com.helger.schotspot.result.model.ResultTarget;

/**
 * One combination that is measured: a dispatch style (the Schematron to XSLT conversion) and an
 * XSLT processor.
 *
 * @param style
 *        The dispatch style. Never <code>null</code>.
 * @param processor
 *        The XSLT processor. Never <code>null</code>.
 * @author Philip Helger
 */
public record BenchmarkTarget (@NonNull EDispatchStyle style, @NonNull EXsltProcessor processor)
{
  /** The separator between style ID and processor ID in the textual form */
  public static final char SEPARATOR = ':';

  public BenchmarkTarget
  {
    ValueEnforcer.notNull (style, "Style");
    ValueEnforcer.notNull (processor, "Processor");
  }

  /**
   * @return The textual form <code>style:processor</code>, e.g. <code>iso:saxon</code>. Never
   *         <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getID ()
  {
    return style.getID () + SEPARATOR + processor.getID ();
  }

  /**
   * @return A human readable name, e.g. <code>ISO skeleton on Saxon</code>. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getDisplayName ()
  {
    return style.getDisplayName () + " on " + processor.getDisplayName ();
  }

  /**
   * @return This target as recorded in a result. Never <code>null</code>.
   */
  @NonNull
  public ResultTarget getAsResultTarget ()
  {
    return new ResultTarget (style.getAsResultStyle (), processor.getAsResultProcessor ());
  }

  /**
   * Prepare the Schematron for this target with ph-schematron: convert it to XSLT with the engine
   * of the style and compile it with the processor.
   *
   * @param aSchematronFile
   *        The Schematron. May not be <code>null</code>.
   * @return The resource and the errors of the preparation. Never <code>null</code>.
   */
  @NonNull
  public SchematronEngineResource createEngineResource (@NonNull final File aSchematronFile)
  {
    ValueEnforcer.notNull (aSchematronFile, "SchematronFile");
    final ISchematronXsltProcessor aProcessor = SchematronEngineFactory.getXsltProcessor (style.getEngine (),
                                                                                          processor.getID ());
    return SchematronEngineFactory.createResource (aSchematronFile,
                                                   new SchematronEngineSettings ().setEngine (style.getEngine ())
                                                                                  .setXsltProcessor (aProcessor));
  }

  /**
   * @param aEngineRes
   *        The result of {@link #createEngineResource(File)}. May not be <code>null</code>.
   * @return The text of the first error of the preparation, or a generic text. Never
   *         <code>null</code>.
   */
  @NonNull
  public static String getErrorText (@NonNull final SchematronEngineResource aEngineRes)
  {
    final IError aFirst = aEngineRes.errors ().findFirst (IError::isError);
    return aFirst != null ? aFirst.getAsString (Locale.ROOT) : "The Schematron could not be prepared";
  }

  /**
   * Parse the textual form <code>style:processor</code>.
   *
   * @param sID
   *        The text to parse. May be <code>null</code>.
   * @return <code>null</code> if the text cannot be parsed.
   */
  @Nullable
  public static BenchmarkTarget parseOrNull (@Nullable final String sID)
  {
    if (StringHelper.isEmpty (sID))
      return null;
    final int nIdx = sID.indexOf (SEPARATOR);
    if (nIdx < 0)
      return null;
    final EDispatchStyle eStyle = EDispatchStyle.getFromIDOrNull (sID.substring (0, nIdx));
    final EXsltProcessor eProcessor = EXsltProcessor.getFromIDOrNull (sID.substring (nIdx + 1));
    if (eStyle == null || eProcessor == null)
      return null;
    return new BenchmarkTarget (eStyle, eProcessor);
  }

  /**
   * @param aStyles
   *        The styles. May not be <code>null</code>.
   * @param aProcessors
   *        The processors. May not be <code>null</code>.
   * @return All combinations, style by style. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <BenchmarkTarget> getAllCombinations (@NonNull final Iterable <EDispatchStyle> aStyles,
                                                                   @NonNull final Iterable <EXsltProcessor> aProcessors)
  {
    ValueEnforcer.notNull (aStyles, "Styles");
    ValueEnforcer.notNull (aProcessors, "Processors");
    final ICommonsList <BenchmarkTarget> ret = new CommonsArrayList <> ();
    for (final EDispatchStyle eStyle : aStyles)
      for (final EXsltProcessor eProcessor : aProcessors)
        ret.add (new BenchmarkTarget (eStyle, eProcessor));
    return ret;
  }
}
