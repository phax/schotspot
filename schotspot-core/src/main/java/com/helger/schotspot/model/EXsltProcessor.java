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
import com.helger.schematron.phoxtrot.PhoxtrotXsltProcessor;
import com.helger.schematron.saxon.SaxonXsltProcessor;
import com.helger.schotspot.result.model.ResultProcessor;

/**
 * The XSLT processors a Schematron is measured on.
 *
 * @author Philip Helger
 */
public enum EXsltProcessor implements IHasID <String>
{
  /** Saxon HE */
  SAXON (SaxonXsltProcessor.ID, "Saxon"),
  /** phoxtrot */
  PHOXTROT (PhoxtrotXsltProcessor.ID, "phoxtrot");

  private final String m_sID;
  private final String m_sDisplayName;

  EXsltProcessor (@NonNull @Nonempty final String sID, @NonNull @Nonempty final String sDisplayName)
  {
    m_sID = sID;
    m_sDisplayName = sDisplayName;
  }

  /**
   * @return The ID of the processor in ph-schematron. Never <code>null</code>.
   */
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
   * @return This processor as recorded in a result. Never <code>null</code>.
   */
  @NonNull
  public ResultProcessor getAsResultProcessor ()
  {
    return new ResultProcessor (m_sID, m_sDisplayName);
  }

  @Nullable
  public static EXsltProcessor getFromIDOrNull (@Nullable final String sID)
  {
    return EnumHelper.getFromIDCaseInsensitiveOrNull (EXsltProcessor.class, sID);
  }
}
