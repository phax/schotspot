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

import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.StackTrace;

/**
 * JFR event: the cost of one profiled item (a Schematron expression or a part of the generated
 * XSLT) on one document, aggregated over all its evaluations on that document in a measured
 * profiling round. Committed by the {@link ExpressionProfiler} only
 * when JFR records it, so it costs nothing otherwise. Open a recording in JDK Mission Control and
 * correlate it with the hot methods of the same time range.
 * <p>
 * The fields are package private and set by the profiler; JMC shows their labels.
 *
 * @author Philip Helger
 */
@Name ("com.helger.schotspot.ExpressionEvaluation")
@Label ("Schematron expression evaluation")
@Category ({ "schotspot", "Profiling" })
@Description ("Cost of one Schematron expression or part of the generated XSLT on one document")
@StackTrace (false)
public final class ExpressionEvaluationEvent extends Event
{
  @Label ("Dispatch style")
  String m_sStyle;

  @Label ("Document")
  String m_sDocument;

  @Label ("Pattern")
  String m_sPattern;

  @Label ("Rule")
  String m_sRule;

  @Label ("Assert or report")
  String m_sAssertID;

  @Label ("Kind")
  String m_sKind;

  @Label ("Expression")
  String m_sExpression;

  @Label ("Location in the generated XSLT")
  String m_sXsltLocation;

  @Label ("Evaluations")
  long m_nEvaluations;

  @Label ("Steps")
  long m_nSteps;

  @Label ("Nanoseconds")
  long m_nNanos;

  @Label ("Allocated bytes")
  long m_nAllocatedBytes;
}
