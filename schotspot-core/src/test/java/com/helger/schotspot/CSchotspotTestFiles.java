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
package com.helger.schotspot;

import java.io.File;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.run.HotspotSettings;

/**
 * Test files and settings shared by the tests.
 *
 * @author Philip Helger
 */
@Immutable
public final class CSchotspotTestFiles
{
  /** A small Schematron with two patterns, rule lets, an attribute rule and asserts without ID */
  public static final File SIMPLE_SCH = new File ("src/test/resources/simple/orders.sch");
  /**
   * The simple Schematron in XPath 1.0 with the query binding <code>xslt</code> (for SchXslt for
   * XSLT 1)
   */
  public static final File SIMPLE_XSLT1_SCH = new File ("src/test/resources/simple/orders-xslt1.sch");
  /** A document without failed asserts */
  public static final File SIMPLE_VALID = new File ("src/test/resources/simple/orders-valid.xml");
  /** A document with failed asserts */
  public static final File SIMPLE_INVALID = new File ("src/test/resources/simple/orders-invalid.xml");
  /** A document on which the validation stops with a runtime error */
  public static final File SIMPLE_ERROR = new File ("src/test/resources/simple/orders-error.xml");

  private CSchotspotTestFiles ()
  {}

  /**
   * @return The documents of the simple Schematron. Never <code>null</code>.
   */
  @NonNull
  public static ICommonsList <File> getSimpleDocuments ()
  {
    return new CommonsArrayList <> (SIMPLE_VALID, SIMPLE_INVALID, SIMPLE_ERROR);
  }

  /**
   * @return Settings that make a run fast: one fork in this JVM, very short iterations. The numbers
   *         are meaningless, only the mechanics are tested. Never <code>null</code>.
   */
  @NonNull
  public static HotspotSettings createFastSettings ()
  {
    final HotspotSettings ret = new HotspotSettings ().setQuick (true);
    ret.benchmarkSettings ()
       .setForkJvm (false)
       .setForks (1)
       .setWarmupIterations (1)
       .setMaxWarmupIterations (2)
       .setMeasurementIterations (3)
       .setIterationMillis (20);
    ret.profileSettings ().setWarmupMillis (50).setMeasuredRounds (2);
    return ret;
  }
}
