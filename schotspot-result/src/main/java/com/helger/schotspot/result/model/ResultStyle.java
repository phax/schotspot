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
 * A dispatch style (the way a Schematron is turned into XSLT, e.g. the ISO skeleton or SchXslt2) as
 * recorded in a result. The result model does not know the engines; it only keeps their ID and
 * name, so that results stay readable without any Schematron engine and new styles need no change
 * here.
 *
 * @param id
 *        The ID, e.g. <code>iso</code>. Never <code>null</code> nor empty.
 * @param displayName
 *        A human readable name, e.g. <code>ISO skeleton</code>. Never <code>null</code> nor empty.
 * @author Philip Helger
 */
public record ResultStyle (@NonNull @Nonempty String id, @NonNull @Nonempty String displayName)
{
  public ResultStyle
  {
    ValueEnforcer.notEmpty (id, "ID");
    ValueEnforcer.notEmpty (displayName, "DisplayName");
  }
}
