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
 * An XSLT processor (e.g. Saxon or phoxtrot) as recorded in a result.
 *
 * @param id
 *        The ID, e.g. <code>saxon</code>. Never <code>null</code> nor empty.
 * @param displayName
 *        A human readable name, e.g. <code>Saxon</code>. Never <code>null</code> nor empty.
 * @author Philip Helger
 */
public record ResultProcessor (@NonNull @Nonempty String id, @NonNull @Nonempty String displayName)
{
  public ResultProcessor
  {
    ValueEnforcer.notEmpty (id, "ID");
    ValueEnforcer.notEmpty (displayName, "DisplayName");
  }
}
