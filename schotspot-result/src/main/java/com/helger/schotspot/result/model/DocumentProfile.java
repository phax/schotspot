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
import org.jspecify.annotations.Nullable;

import com.helger.base.enforce.ValueEnforcer;

/**
 * The profile of one document.
 *
 * @param documentName
 *        The name of the document. Never <code>null</code>.
 * @param nanos
 *        The time of the whole transformation of this document (without parsing, with the creation
 *        of the SVRL), last measured round.
 * @param steps
 *        The phoxtrot steps of all profiled items on this document.
 * @param errorMessage
 *        The error that ended the transformation of this document, or <code>null</code>.
 * @author Philip Helger
 */
public record DocumentProfile (@NonNull String documentName, long nanos, long steps, @Nullable String errorMessage)
{
  public DocumentProfile
  {
    ValueEnforcer.notNull (documentName, "DocumentName");
  }
}
