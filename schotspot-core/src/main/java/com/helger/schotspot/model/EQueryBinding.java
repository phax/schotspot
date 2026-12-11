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
import com.helger.base.id.IHasID;
import com.helger.base.lang.EnumHelper;
import com.helger.base.string.StringHelper;

/**
 * The query bindings of ISO Schematron that are supported.
 *
 * @author Philip Helger
 */
public enum EQueryBinding implements IHasID <String>
{
  /** <code>xslt</code> - XSLT 1.0 with XPath 1.0. Also the default if no query binding is given. */
  XSLT1 ("xslt", true),
  /** <code>xslt2</code> - XSLT 2.0 with XPath 2.0 */
  XSLT2 ("xslt2", false),
  /** <code>xslt3</code> - XSLT 3.0 with XPath 3.1 */
  XSLT3 ("xslt3", false);

  private final String m_sID;
  private final boolean m_bXPath1;

  EQueryBinding (@NonNull @Nonempty final String sID, final boolean bXPath1)
  {
    m_sID = sID;
    m_bXPath1 = bXPath1;
  }

  /**
   * @return The value of the <code>queryBinding</code> attribute. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_sID;
  }

  /**
   * @return <code>true</code> if only XPath 1.0 may be used.
   */
  public boolean isXPath1 ()
  {
    return m_bXPath1;
  }

  /**
   * Resolve the value of a <code>queryBinding</code> attribute. The comparison ignores case, as the
   * engines of ph-schematron do.
   *
   * @param sQueryBinding
   *        The attribute value. May be <code>null</code>.
   * @return {@link #XSLT1} for <code>null</code> or an empty value (the ISO default),
   *         <code>null</code> for an unsupported query binding.
   */
  @Nullable
  public static EQueryBinding getFromQueryBindingOrNull (@Nullable final String sQueryBinding)
  {
    if (StringHelper.isEmpty (sQueryBinding))
      return XSLT1;

    return EnumHelper.getFromIDCaseInsensitiveOrNull (EQueryBinding.class, sQueryBinding.trim ());
  }
}
