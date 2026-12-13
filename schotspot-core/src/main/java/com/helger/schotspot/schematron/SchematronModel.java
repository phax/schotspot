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
package com.helger.schotspot.schematron;

import java.io.File;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.io.resource.FileSystemResource;
import com.helger.schematron.exchange.PSReader;
import com.helger.schematron.exchange.SchematronReadException;
import com.helger.schematron.model.PSSchema;
import com.helger.schematron.preprocess.PSPreprocessor;
import com.helger.schematron.preprocess.SchematronPreprocessException;
import com.helger.schematron.purexslt.binding.PureXsltQueryBindingTransform;
import com.helger.schotspot.model.EQueryBinding;

/**
 * A Schematron read and preprocessed for the profiler: includes resolved, abstract patterns and
 * rules instantiated, IDs kept as written. The profiler maps the costs of the generated XSLT back to
 * its patterns, rules, lets and asserts.
 *
 * @author Philip Helger
 */
@Immutable
public final class SchematronModel
{
  private final File m_aSchematronFile;
  private final PSSchema m_aPreprocessedSchema;
  private final EQueryBinding m_eQueryBinding;

  private SchematronModel (@NonNull final File aSchematronFile,
                           @NonNull final PSSchema aPreprocessedSchema,
                           @NonNull final EQueryBinding eQueryBinding)
  {
    m_aSchematronFile = aSchematronFile;
    m_aPreprocessedSchema = aPreprocessedSchema;
    m_eQueryBinding = eQueryBinding;
  }

  /**
   * @return The Schematron file. Never <code>null</code>.
   */
  @NonNull
  public File getSchematronFile ()
  {
    return m_aSchematronFile;
  }

  /**
   * @return The preprocessed Schematron. Never <code>null</code>.
   */
  @NonNull
  public PSSchema getPreprocessedSchema ()
  {
    return m_aPreprocessedSchema;
  }

  /**
   * @return The query binding. Never <code>null</code>.
   */
  @NonNull
  public EQueryBinding getQueryBinding ()
  {
    return m_eQueryBinding;
  }

  /**
   * Read and preprocess a Schematron.
   *
   * @param aSchematronFile
   *        The Schematron file. May not be <code>null</code>.
   * @return The model. Never <code>null</code>.
   * @throws SchematronReadException
   *         If the Schematron cannot be read
   * @throws SchematronPreprocessException
   *         If the Schematron cannot be preprocessed
   * @throws IllegalArgumentException
   *         If the query binding is not supported
   */
  @NonNull
  public static SchematronModel create (@NonNull final File aSchematronFile) throws SchematronReadException, SchematronPreprocessException
  {
    ValueEnforcer.notNull (aSchematronFile, "SchematronFile");

    // Lets may carry their value as element content (a node tree instead of an expression)
    final PSSchema aSchema = new PSReader (new FileSystemResource (aSchematronFile)).setPreserveLetBodyElements (true)
                                                                                    .readSchema ();
    final EQueryBinding eQueryBinding = EQueryBinding.getFromQueryBindingOrNull (aSchema.getQueryBinding ());
    if (eQueryBinding == null)
      throw new IllegalArgumentException ("The query binding '" +
                                          aSchema.getQueryBinding () +
                                          "' of '" +
                                          aSchematronFile +
                                          "' is not supported");

    final PSPreprocessor aPreprocessor = PSPreprocessor.createPreprocessorWithoutInformationLoss (PureXsltQueryBindingTransform.getInstance ());
    aPreprocessor.setMakeIDsUnique (false);
    final PSSchema aPreprocessed = aPreprocessor.getForcedPreprocessedSchema (aSchema);
    return new SchematronModel (aSchematronFile, aPreprocessed, eQueryBinding);
  }
}
