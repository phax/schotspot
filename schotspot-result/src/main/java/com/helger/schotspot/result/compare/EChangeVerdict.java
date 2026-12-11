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
package com.helger.schotspot.result.compare;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.base.id.IHasID;
import com.helger.base.lang.EnumHelper;

/**
 * The verdict on the change of a target between two runs.
 *
 * @author Philip Helger
 */
public enum EChangeVerdict implements IHasID <String>
{
  /** Faster, and the confidence intervals do not overlap */
  FASTER ("faster"),
  /** Slower, and the confidence intervals do not overlap */
  SLOWER ("slower"),
  /** The confidence intervals overlap: the change is within the noise */
  NO_SIGNIFICANT_CHANGE ("no-significant-change"),
  /** The target was not measured in both runs */
  NOT_COMPARABLE ("not-comparable");

  private final String m_sID;

  EChangeVerdict (@NonNull @Nonempty final String sID)
  {
    m_sID = sID;
  }

  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_sID;
  }

  @Nullable
  public static EChangeVerdict getFromIDOrNull (@Nullable final String sID)
  {
    return EnumHelper.getFromIDOrNull (EChangeVerdict.class, sID);
  }
}
