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
package com.helger.schotspot.run;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.schotspot.bench.BenchmarkResult;
import com.helger.schotspot.model.EDispatchStyle;
import com.helger.schotspot.profile.ProfileResult;

/**
 * The complete result of one run: what was measured, where, with which settings, the end-to-end
 * benchmark, the per-expression profiles and the fidelity checks. It is written as JSON (see
 * {@link com.helger.schotspot.result.HotspotResultJson}) and can be read back to compare
 * runs.
 *
 * @param formatVersion
 *        The version of the JSON format.
 * @param toolVersion
 *        The version of schotspot. Never <code>null</code>.
 * @param startedAt
 *        The start of the run as ISO 8601 date time with offset. Never <code>null</code>.
 * @param schematronPath
 *        The Schematron path as given. Never <code>null</code>.
 * @param schematronSha256
 *        The SHA-256 of the Schematron file. Never <code>null</code>.
 * @param queryBinding
 *        The query binding of the Schematron. Never <code>null</code>.
 * @param documents
 *        The documents. Never <code>null</code>.
 * @param environment
 *        The environment. Never <code>null</code>.
 * @param settings
 *        The settings. Never <code>null</code>.
 * @param benchmark
 *        The end-to-end benchmark. <code>null</code> if it was disabled.
 * @param profiles
 *        The per-expression profile per dispatch style. Never <code>null</code>.
 * @param fidelity
 *        The fidelity check per profiled dispatch style. Never <code>null</code>.
 * @param profilerLimitations
 *        Constructs of the Schematron the profiler does not evaluate like the pipelines. Never
 *        <code>null</code>.
 * @param warnings
 *        Everything that makes the numbers less reliable. Never <code>null</code>.
 * @author Philip Helger
 */
public record HotspotRunResult (int formatVersion,
                                @NonNull String toolVersion,
                                @NonNull String startedAt,
                                @NonNull String schematronPath,
                                @NonNull String schematronSha256,
                                @NonNull String queryBinding,
                                @NonNull ICommonsList <DocumentInfo> documents,
                                @NonNull EnvironmentInfo environment,
                                @NonNull RunSettingsInfo settings,
                                @Nullable BenchmarkResult benchmark,
                                @NonNull ICommonsList <ProfileResult> profiles,
                                @NonNull ICommonsList <FidelityResult> fidelity,
                                @NonNull ICommonsList <String> profilerLimitations,
                                @NonNull ICommonsList <String> warnings)
{
  /** The current version of the JSON format */
  public static final int CURRENT_FORMAT_VERSION = 1;

  public HotspotRunResult
  {
    ValueEnforcer.notNull (toolVersion, "ToolVersion");
    ValueEnforcer.notNull (startedAt, "StartedAt");
    ValueEnforcer.notNull (schematronPath, "SchematronPath");
    ValueEnforcer.notNull (schematronSha256, "SchematronSha256");
    ValueEnforcer.notNull (queryBinding, "QueryBinding");
    ValueEnforcer.notNull (documents, "Documents");
    ValueEnforcer.notNull (environment, "Environment");
    ValueEnforcer.notNull (settings, "Settings");
    ValueEnforcer.notNull (profiles, "Profiles");
    ValueEnforcer.notNull (fidelity, "Fidelity");
    ValueEnforcer.notNull (profilerLimitations, "ProfilerLimitations");
    ValueEnforcer.notNull (warnings, "Warnings");
    documents = new CommonsArrayList <> (documents);
    profiles = new CommonsArrayList <> (profiles);
    fidelity = new CommonsArrayList <> (fidelity);
    profilerLimitations = new CommonsArrayList <> (profilerLimitations);
    warnings = new CommonsArrayList <> (warnings);
  }

  /**
   * @return The names of the documents in order. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllDocumentNames ()
  {
    return documents.getAllMapped (DocumentInfo::name);
  }

  /**
   * @param eStyle
   *        The style. May be <code>null</code>.
   * @return The profile of the style or <code>null</code>.
   */
  @Nullable
  public ProfileResult getProfile (@Nullable final EDispatchStyle eStyle)
  {
    return profiles.findFirst (x -> x.style () == eStyle);
  }

  /**
   * @param eStyle
   *        The style. May be <code>null</code>.
   * @return The fidelity check of the style or <code>null</code>.
   */
  @Nullable
  public FidelityResult getFidelity (@Nullable final EDispatchStyle eStyle)
  {
    return fidelity.findFirst (x -> x.style () == eStyle);
  }
}
