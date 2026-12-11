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
package com.helger.schotspot.result.model;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.base.enforce.ValueEnforcer;

/**
 * One measured combination: a dispatch style on an XSLT processor.
 *
 * @param style
 *        The dispatch style. Never <code>null</code>.
 * @param processor
 *        The XSLT processor. Never <code>null</code>.
 * @author Philip Helger
 */
public record ResultTarget (@NonNull ResultStyle style, @NonNull ResultProcessor processor)
{
  /** The separator between style ID and processor ID in {@link #getID()} */
  public static final char SEPARATOR = ':';

  public ResultTarget
  {
    ValueEnforcer.notNull (style, "Style");
    ValueEnforcer.notNull (processor, "Processor");
  }

  /**
   * @return The ID <code>style:processor</code>, e.g. <code>iso:saxon</code>. Never
   *         <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getID ()
  {
    return style.id () + SEPARATOR + processor.id ();
  }

  /**
   * @return A human readable name, e.g. <code>ISO skeleton on Saxon</code>. Never
   *         <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getDisplayName ()
  {
    return style.displayName () + " on " + processor.displayName ();
  }
}
