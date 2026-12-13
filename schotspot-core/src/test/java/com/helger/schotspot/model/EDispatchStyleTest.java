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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.schematron.ESchematronEngine;

/**
 * Test class for class {@link EDispatchStyle}.
 *
 * @author Philip Helger
 */
public final class EDispatchStyleTest
{
  @Test
  public void testBasic ()
  {
    for (final EDispatchStyle e : EDispatchStyle.values ())
    {
      assertSame (e, EDispatchStyle.getFromIDOrNull (e.getID ()));
      assertSame (e, EDispatchStyle.getFromIDOrNull (e.getID ().toUpperCase ()));
    }
    assertNull (EDispatchStyle.getFromIDOrNull ("unknown"));
    assertSame (ESchematronEngine.SCHXSLT1, EDispatchStyle.getFromIDOrNull ("schxslt").getEngine ());
    assertSame (ESchematronEngine.SCHXSLT1_XSLT1, EDispatchStyle.getFromIDOrNull ("schxslt-xslt1").getEngine ());
    assertSame (ESchematronEngine.PURE_XSLT, EDispatchStyle.getFromIDOrNull ("pure-xslt").getEngine ());
    // SchXslt and pure-xslt are only measured when selected
    assertEquals (new CommonsArrayList <> (EDispatchStyle.ISO, EDispatchStyle.SCHXSLT2), EDispatchStyle.getAllDefault ());
  }
}
