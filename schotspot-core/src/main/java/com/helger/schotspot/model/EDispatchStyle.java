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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.id.IHasID;
import com.helger.base.lang.EnumHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schematron.ESchematronEngine;
import com.helger.schotspot.result.model.ResultStyle;

/**
 * The ways a Schematron is turned into XSLT, which decide how its patterns and rules are applied to
 * a document.
 *
 * @author Philip Helger
 */
public enum EDispatchStyle implements IHasID <String>
{
  /**
   * The ISO Schematron skeleton: every pattern traverses the document on its own; per node the first
   * matching rule of the pattern fires and the later rules of that pattern are not even matched.
   */
  ISO ("iso", "ISO skeleton", ESchematronEngine.ISO_SCHEMATRON, true),
  /**
   * SchXslt 1 for XSLT 1.0 (query binding <code>xslt</code> or none only): like the ISO skeleton,
   * every pattern traverses the document on its own in a mode of its own; per node the first
   * matching rule of the pattern fires. Not measured by default.
   */
  SCHXSLT1_XSLT1 ("schxslt-xslt1", "SchXslt (XSLT 1)", ESchematronEngine.SCHXSLT1_XSLT1, false),
  /**
   * SchXslt 1 for XSLT 2.0 (query binding <code>xslt2</code> only): like SchXslt2, one traversal
   * for all patterns; per node every rule of every pattern is matched, the first matching rule of
   * each pattern fires and the later matching rules of the same pattern are suppressed. Not measured
   * by default.
   */
  SCHXSLT1 ("schxslt", "SchXslt (XSLT 2)", ESchematronEngine.SCHXSLT1, false),
  /**
   * SchXslt 2: one traversal for all patterns (of the same <code>documents</code>); per node every
   * rule of every pattern is matched in document order, the first matching rule of each pattern
   * fires and the later matching rules of the same pattern are suppressed. Rules of a
   * <code>sch:group</code> always fire.
   */
  SCHXSLT2 ("schxslt2", "SchXslt2", ESchematronEngine.SCHXSLT2, true),
  /**
   * pure-xslt of ph-schematron (the XSLT is generated in Java): like the ISO skeleton, every
   * pattern traverses the document on its own in a mode of its own; per node the first matching
   * rule of the pattern fires. Not measured by default.
   */
  PURE_XSLT ("pure-xslt", "pure-xslt", ESchematronEngine.PURE_XSLT, false);

  private final String m_sID;
  private final String m_sDisplayName;
  private final ESchematronEngine m_eEngine;
  private final boolean m_bDefault;

  EDispatchStyle (@NonNull @Nonempty final String sID,
                  @NonNull @Nonempty final String sDisplayName,
                  @NonNull final ESchematronEngine eEngine,
                  final boolean bDefault)
  {
    m_sID = sID;
    m_sDisplayName = sDisplayName;
    m_eEngine = eEngine;
    m_bDefault = bDefault;
  }

  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_sID;
  }

  /**
   * @return A human readable name. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getDisplayName ()
  {
    return m_sDisplayName;
  }

  /**
   * @return The ph-schematron engine that implements this style. Never <code>null</code>.
   */
  @NonNull
  public ESchematronEngine getEngine ()
  {
    return m_eEngine;
  }

  /**
   * @return <code>true</code> if this style is measured when no style is selected explicitly.
   */
  public boolean isDefault ()
  {
    return m_bDefault;
  }

  /**
   * @return This style as recorded in a result. Never <code>null</code>.
   */
  @NonNull
  public ResultStyle getAsResultStyle ()
  {
    return new ResultStyle (m_sID, m_sDisplayName);
  }

  /**
   * @return The styles that are measured when no style is selected explicitly (ISO skeleton and
   *         SchXslt2), in the order of the enum. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <EDispatchStyle> getAllDefault ()
  {
    return new CommonsArrayList <> (values ()).getAll (EDispatchStyle::isDefault);
  }

  @Nullable
  public static EDispatchStyle getFromIDOrNull (@Nullable final String sID)
  {
    return EnumHelper.getFromIDCaseInsensitiveOrNull (EDispatchStyle.class, sID);
  }
}
