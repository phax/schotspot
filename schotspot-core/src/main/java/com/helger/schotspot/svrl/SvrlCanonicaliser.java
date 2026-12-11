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
package com.helger.schotspot.svrl;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.NonNull;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsTreeMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsSortedMap;
import com.helger.schematron.svrl.CSVRL;
import com.helger.xml.serialize.write.EXMLCharMode;
import com.helger.xml.serialize.write.EXMLIncorrectCharacterHandling;
import com.helger.xml.serialize.write.EXMLSerializeVersion;
import com.helger.xml.serialize.write.XMLMaskHelper;

/**
 * Turns the results of an SVRL document into canonical text lines, one per failed assert and
 * successful report, so that the output of two runs can be compared: element name, all attributes
 * except <code>test</code> sorted by name, then the content (child elements recursively, text as
 * is; whitespace-only text ignored). Generated IDs are replaced by numbered placeholders.
 * <p>
 * Derived from <code>SVRLComparisonHelper</code> of <code>ph-schematron-it</code> (test code
 * there); to be replaced when that helper moves to the main code of ph-schematron.
 *
 * @author Philip Helger
 */
@Immutable
public final class SvrlCanonicaliser
{
  /** The attribute that is excluded: it holds the (possibly rewritten) test expression */
  public static final String ATTR_TEST = "test";

  /**
   * A complete <code>generate-id()</code> value: Saxon on a wrapped DOM (<code>w84110aab7</code>),
   * Saxon on its own tree (<code>d84976e9</code>), phoxtrot (<code>d1n1</code>).
   */
  private static final Pattern GENERATED_ID = Pattern.compile ("\\b(?:w[0-9]+[a-z][0-9a-z]*|d[0-9]+e[0-9]+|d[0-9]+n[0-9]+)\\b");

  private SvrlCanonicaliser ()
  {}

  /**
   * Mask a value like the ph-xml serialiser does, so that a value containing markup cannot look like
   * structure (two different results must never have the same canonical form). Invalid XML
   * characters are kept: the text is only compared, never parsed.
   */
  private static char @NonNull [] _mask (@NonNull final EXMLCharMode eMode, @NonNull final String sValue)
  {
    return XMLMaskHelper.getMaskedXMLText (EXMLSerializeVersion.XML_10, eMode, EXMLIncorrectCharacterHandling.WRITE_TO_FILE_NO_LOG, sValue);
  }

  private static void _appendStartTag (@NonNull final Element aElement, @NonNull final StringBuilder aSB)
  {
    aSB.append ('<').append (aElement.getLocalName ());
    final ICommonsSortedMap <String, String> aAttrs = new CommonsTreeMap <> ();
    final NamedNodeMap aAttrMap = aElement.getAttributes ();
    for (int i = 0; i < aAttrMap.getLength (); ++i)
    {
      final Attr aAttr = (Attr) aAttrMap.item (i);
      if (!"http://www.w3.org/2000/xmlns/".equals (aAttr.getNamespaceURI ()) && !ATTR_TEST.equals (aAttr.getName ()))
        aAttrs.put (aAttr.getName (), aAttr.getValue ());
    }
    aAttrs.forEach ( (k, v) -> aSB.append (' ').append (k).append ("=\"").append (_mask (EXMLCharMode.ATTRIBUTE_VALUE_DOUBLE_QUOTES, v)).append ('"'));
    aSB.append ('>');
  }

  private static void _appendRecursive (@NonNull final Element aElement, @NonNull final StringBuilder aSB)
  {
    _appendStartTag (aElement, aSB);
    for (Node aChild = aElement.getFirstChild (); aChild != null; aChild = aChild.getNextSibling ())
    {
      if (aChild instanceof final Element aChildElement)
        _appendRecursive (aChildElement, aSB);
      else
        if (aChild.getNodeType () == Node.TEXT_NODE || aChild.getNodeType () == Node.CDATA_SECTION_NODE)
        {
          final String sText = aChild.getNodeValue ();
          if (!sText.isBlank ())
            aSB.append (_mask (EXMLCharMode.TEXT, sText));
        }
    }
    aSB.append ("</").append (aElement.getLocalName ()).append ('>');
  }

  @NonNull
  private static String _normaliseGeneratedIDs (@NonNull final String sText,
                                                @NonNull final ICommonsMap <String, String> aMapping)
  {
    final Matcher aMatcher = GENERATED_ID.matcher (sText);
    final StringBuilder aSB = new StringBuilder ();
    while (aMatcher.find ())
    {
      final String sReplacement = aMapping.computeIfAbsent (aMatcher.group (), k -> "GENID-" + (aMapping.size () + 1));
      aMatcher.appendReplacement (aSB, sReplacement);
    }
    aMatcher.appendTail (aSB);
    return aSB.toString ();
  }

  /**
   * @param aElement
   *        An element. May not be <code>null</code>.
   * @return <code>true</code> if it is an SVRL <code>failed-assert</code> or
   *         <code>successful-report</code>.
   */
  public static boolean isResultElement (@NonNull final Element aElement)
  {
    return CSVRL.SVRL_NAMESPACE_URI.equals (aElement.getNamespaceURI ()) &&
           ("failed-assert".equals (aElement.getLocalName ()) || "successful-report".equals (aElement.getLocalName ()));
  }

  /**
   * @param aSVRL
   *        The SVRL document. May not be <code>null</code>.
   * @return The number of <code>svrl:fired-rule</code> elements.
   */
  public static int getFiredRuleCount (@NonNull final Document aSVRL)
  {
    ValueEnforcer.notNull (aSVRL, "SVRL");
    int ret = 0;
    for (Node aChild = aSVRL.getDocumentElement ().getFirstChild (); aChild != null; aChild = aChild.getNextSibling ())
      if (aChild instanceof final Element aChildElement &&
          CSVRL.SVRL_NAMESPACE_URI.equals (aChildElement.getNamespaceURI ()) &&
          "fired-rule".equals (aChildElement.getLocalName ()))
        ret++;
    return ret;
  }

  /**
   * Get the failed asserts and successful reports of an SVRL document as canonical lines, in
   * document order.
   *
   * @param aSVRL
   *        The SVRL document. May not be <code>null</code>.
   * @return The lines. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <String> getCanonicalResults (@NonNull final Document aSVRL)
  {
    ValueEnforcer.notNull (aSVRL, "SVRL");
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    final ICommonsMap <String, String> aIDMapping = new CommonsHashMap <> ();
    final Element aRoot = aSVRL.getDocumentElement ();
    for (Node aChild = aRoot.getFirstChild (); aChild != null; aChild = aChild.getNextSibling ())
      if (aChild instanceof final Element aChildElement && isResultElement (aChildElement))
      {
        final StringBuilder aSB = new StringBuilder ();
        _appendRecursive (aChildElement, aSB);
        ret.add (_normaliseGeneratedIDs (aSB.toString (), aIDMapping));
      }
    return ret;
  }
}
