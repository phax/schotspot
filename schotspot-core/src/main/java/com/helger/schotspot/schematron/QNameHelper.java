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

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.phoxtrot.xdm.XdmQName;
import com.helger.phoxtrot.xpath.context.StaticContext;

/**
 * Resolves the names of <code>sch:let</code> variables.
 *
 * @author Philip Helger
 */
@Immutable
public final class QNameHelper
{
  private QNameHelper ()
  {}

  /**
   * @param sName
   *        A variable or function name as written in the Schematron, optionally with prefix. May not
   *        be <code>null</code>.
   * @param aSC
   *        The static context with the namespaces of the <code>sch:ns</code> elements. May not be
   *        <code>null</code>.
   * @return The QName with the prefix resolved. An unknown prefix gives a name without namespace.
   */
  @NonNull
  public static XdmQName getQName (@NonNull final String sName, @NonNull final StaticContext aSC)
  {
    final int nColon = sName.indexOf (':');
    if (nColon > 0)
    {
      final String sNamespaceUri = aSC.getNamespaceUri (sName.substring (0, nColon));
      if (sNamespaceUri != null)
        return new XdmQName (sNamespaceUri, sName.substring (nColon + 1));
    }
    return new XdmQName (sName);
  }
}
