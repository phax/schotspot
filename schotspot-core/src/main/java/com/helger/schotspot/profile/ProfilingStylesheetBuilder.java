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
package com.helger.schotspot.profile;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsSet;
import com.helger.schematron.model.AbstractPSPatternLike;
import com.helger.schematron.model.PSLet;
import com.helger.schematron.model.PSNS;
import com.helger.schematron.model.PSSchema;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.model.EQueryBinding;
import com.helger.xml.microdom.IMicroDocument;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroDocument;
import com.helger.xml.microdom.serialize.MicroWriter;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.serialize.write.XMLWriterSettings;

/**
 * Builds the stylesheet the profiler evaluates its expressions against: no templates, only the
 * declarations of the Schematron that its expressions may use - the namespaces of the
 * <code>sch:ns</code> elements, the foreign elements (<code>xsl:function</code>,
 * <code>xsl:key</code>, ...) and the global and pattern lets as global variables (as the ISO
 * skeleton and SchXslt2 do). Phase lets are left out; of several lets with the same name only the
 * first is kept.
 * <p>
 * A let with element content and without <code>as</code> is a temporary tree (a document node) on
 * the ISO skeleton, but a sequence of the elements (<code>as="node()*"</code>) on SchXslt2; the
 * builder follows the style.
 *
 * @author Philip Helger
 */
@Immutable
public final class ProfilingStylesheetBuilder
{
  /** The XSLT namespace URI */
  public static final String XSLT_NS = "http://www.w3.org/1999/XSL/Transform";
  /** The XML Schema namespace URI */
  public static final String XS_NS = "http://www.w3.org/2001/XMLSchema";
  /** The prefix the ISO skeleton declares for {@link #XS_NS} */
  public static final String XS_PREFIX = "xs";

  private ProfilingStylesheetBuilder ()
  {}

  private static void _addLets (@NonNull final IMicroElement aRoot,
                                @NonNull final Iterable <PSLet> aLets,
                                @NonNull final ICommonsSet <String> aNames,
                                @NonNull final EDispatchStyle eStyle)
  {
    for (final PSLet aLet : aLets)
      if (StringHelper.isNotEmpty (aLet.getName ()) && aNames.add (aLet.getName ()))
      {
        final IMicroElement aVar = aRoot.addElementNS (XSLT_NS, "variable");
        aVar.setAttribute ("name", aLet.getName ());
        if (StringHelper.isNotEmpty (aLet.getAs ()))
          aVar.setAttribute ("as", aLet.getAs ());
        if (StringHelper.isNotEmpty (aLet.getValue ()))
          aVar.setAttribute ("select", aLet.getValue ());
        else
        {
          if (eStyle == EDispatchStyle.SCHXSLT2 && StringHelper.isEmpty (aLet.getAs ()))
            aVar.setAttribute ("as", "node()*");
          for (final IMicroElement aBody : aLet.getAllBodyElements ())
            aVar.addChild (aBody.getClone ());
        }
      }
  }

  /**
   * Build the stylesheet text.
   *
   * @param aPreprocessedSchema
   *        The preprocessed Schematron. May not be <code>null</code>.
   * @param eQueryBinding
   *        The query binding. May not be <code>null</code>.
   * @param eStyle
   *        The dispatch style. May not be <code>null</code>.
   * @return The stylesheet as XML text. Never <code>null</code>.
   */
  @NonNull
  public static String build (@NonNull final PSSchema aPreprocessedSchema,
                              @NonNull final EQueryBinding eQueryBinding,
                              @NonNull final EDispatchStyle eStyle)
  {
    ValueEnforcer.notNull (aPreprocessedSchema, "PreprocessedSchema");
    ValueEnforcer.notNull (eQueryBinding, "QueryBinding");
    ValueEnforcer.notNull (eStyle, "Style");

    final IMicroDocument aDoc = new MicroDocument ();
    final IMicroElement aRoot = aDoc.addElementNS (XSLT_NS, "stylesheet");
    // The ISO pipeline of ph-schematron runs XPath 1.0 Schematrons with XSLT 2 semantics as well;
    // SchXslt2 always creates XSLT 3.0
    aRoot.setAttribute ("version",
                        eStyle == EDispatchStyle.SCHXSLT2 || eQueryBinding == EQueryBinding.XSLT3 ? "3.0" : "2.0");

    for (final IMicroElement aForeign : aPreprocessedSchema.getAllForeignElements ())
      aRoot.addChild (aForeign.getClone ());

    final ICommonsSet <String> aNames = new CommonsHashSet <> ();
    _addLets (aRoot, aPreprocessedSchema.getAllLets (), aNames, eStyle);
    final ICommonsList <AbstractPSPatternLike> aPatterns = new CommonsArrayList <> ();
    aPatterns.addAll (aPreprocessedSchema.getAllPatterns ());
    aPatterns.addAll (aPreprocessedSchema.getAllGroups ());
    for (final AbstractPSPatternLike aPattern : aPatterns)
      if (!aPattern.isAbstract ())
        _addLets (aRoot, aPattern.getAllLets (), aNames, eStyle);

    final MapBasedNamespaceContext aNSCtx = new MapBasedNamespaceContext ();
    aNSCtx.addMapping ("xsl", XSLT_NS);
    for (final PSNS aNS : aPreprocessedSchema.getAllNSs ())
      if (!"xsl".equals (aNS.getPrefix ()))
        aNSCtx.addMapping (aNS.getPrefix (), aNS.getUri ());
    // The ISO skeleton declares "xs" in the XSLT it creates, and Schematrons rely on it (Factur-X
    // uses xs:decimal without sch:ns); SchXslt2 does not, and rejects such a Schematron
    if (eStyle == EDispatchStyle.ISO && !aNSCtx.isPrefixMapped (XS_PREFIX))
      aNSCtx.addMapping (XS_PREFIX, XS_NS);
    final XMLWriterSettings aXWS = new XMLWriterSettings ().setNamespaceContext (aNSCtx)
                                                           .setPutNamespaceContextPrefixesInRoot (true);
    return MicroWriter.getNodeAsString (aDoc, aXWS);
  }
}
