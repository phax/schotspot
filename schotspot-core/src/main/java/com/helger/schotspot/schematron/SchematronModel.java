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
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.io.resource.FileSystemResource;
import com.helger.schematron.exchange.PSReader;
import com.helger.schematron.exchange.SchematronReadException;
import com.helger.schematron.model.AbstractPSPatternLike;
import com.helger.schematron.model.PSLet;
import com.helger.schematron.model.PSRule;
import com.helger.schematron.model.PSSchema;
import com.helger.schematron.preprocess.PSPreprocessor;
import com.helger.schematron.preprocess.SchematronPreprocessException;
import com.helger.schematron.purexslt.binding.PureXsltQueryBindingTransform;
import com.helger.schotspot.model.EQueryBinding;

/**
 * A Schematron read and preprocessed for the profiler: includes resolved, abstract patterns and
 * rules instantiated, IDs kept as written. It also lists the constructs the profiler does not
 * evaluate like the real pipelines, so that a deviating profile can be explained.
 *
 * @author Philip Helger
 */
@Immutable
public final class SchematronModel
{
  private final File m_aSchematronFile;
  private final PSSchema m_aPreprocessedSchema;
  private final EQueryBinding m_eQueryBinding;
  private final ICommonsList <String> m_aProfilerLimitations;

  private SchematronModel (@NonNull final File aSchematronFile,
                           @NonNull final PSSchema aPreprocessedSchema,
                           @NonNull final EQueryBinding eQueryBinding,
                           @NonNull final ICommonsList <String> aProfilerLimitations)
  {
    m_aSchematronFile = aSchematronFile;
    m_aPreprocessedSchema = aPreprocessedSchema;
    m_eQueryBinding = eQueryBinding;
    m_aProfilerLimitations = aProfilerLimitations;
  }

  @NonNull
  private static ICommonsList <String> _getProfilerLimitations (@NonNull final PSSchema aSchema)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    if (StringHelper.isNotEmpty (aSchema.getDefaultPhase ()) && !"#ALL".equals (aSchema.getDefaultPhase ()))
      ret.add ("The default phase '" +
               aSchema.getDefaultPhase () +
               "' is ignored by the profiler: it evaluates all patterns, the pipelines only the active ones");
    final ICommonsList <AbstractPSPatternLike> aPatterns = new CommonsArrayList <> ();
    aPatterns.addAll (aSchema.getAllPatterns ());
    aPatterns.addAll (aSchema.getAllGroups ());
    for (final AbstractPSPatternLike aPattern : aPatterns)
    {
      if (aPattern.isAbstract ())
        continue;
      if (StringHelper.isNotEmpty (aPattern.getDocuments ()))
        ret.add ("Pattern '" +
                 StringHelper.getNotEmpty (aPattern.getID (), "?") +
                 "' validates other documents (@documents); the profiler evaluates it on the instance itself");
      for (final PSRule aRule : aPattern.getAllRules ())
      {
        if (aRule.isAbstract ())
          continue;
        if (StringHelper.isNotEmpty (aRule.getVisitEach ()))
          ret.add ("Rule '" +
                   StringHelper.getNotEmpty (aRule.getID (), aRule.getContext ()) +
                   "' uses @visit-each, which the profiler ignores");
        for (final PSLet aLet : aRule.getAllLets ())
          if (StringHelper.isEmpty (aLet.getValue ()))
            ret.add ("Rule '" +
                     StringHelper.getNotEmpty (aRule.getID (), aRule.getContext ()) +
                     "' has the let '" +
                     aLet.getName () +
                     "' with element content, which the profiler does not support; the rule is not profiled");
      }
    }
    return ret;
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
   * @return The constructs of this Schematron that the profiler does not evaluate like the real
   *         pipelines. Never <code>null</code> but maybe empty.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllProfilerLimitations ()
  {
    return m_aProfilerLimitations.getClone ();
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
  public static SchematronModel create (@NonNull final File aSchematronFile) throws SchematronReadException,
                                                                              SchematronPreprocessException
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
    return new SchematronModel (aSchematronFile, aPreprocessed, eQueryBinding, _getProfilerLimitations (aPreprocessed));
  }
}
