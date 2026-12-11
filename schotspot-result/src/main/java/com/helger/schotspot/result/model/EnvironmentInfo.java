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

import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;

/**
 * The environment a run was measured in. Two runs are only comparable if it is the same (or the
 * difference is what is being compared, e.g. a new Saxon version).
 *
 * @param javaVersion
 *        <code>java.version</code>. Never <code>null</code>.
 * @param javaVendor
 *        <code>java.vendor</code>. Never <code>null</code>.
 * @param vmName
 *        <code>java.vm.name</code>. Never <code>null</code>.
 * @param osName
 *        <code>os.name</code>. Never <code>null</code>.
 * @param osVersion
 *        <code>os.version</code>. Never <code>null</code>.
 * @param osArch
 *        <code>os.arch</code>. Never <code>null</code>.
 * @param availableProcessors
 *        The number of processors available to the JVM.
 * @param forkJvmArgs
 *        The JVM arguments of the forks (heap and additional arguments). Never <code>null</code>.
 * @param libraryVersions
 *        The versions of the relevant libraries, by name. Never <code>null</code>.
 * @author Philip Helger
 */
public record EnvironmentInfo (@NonNull String javaVersion,
                               @NonNull String javaVendor,
                               @NonNull String vmName,
                               @NonNull String osName,
                               @NonNull String osVersion,
                               @NonNull String osArch,
                               int availableProcessors,
                               @NonNull ICommonsList <String> forkJvmArgs,
                               @NonNull ICommonsOrderedMap <String, String> libraryVersions)
{
  /** Value of an unknown version or property */
  public static final String UNKNOWN = "unknown";

  public EnvironmentInfo
  {
    ValueEnforcer.notNull (javaVersion, "JavaVersion");
    ValueEnforcer.notNull (javaVendor, "JavaVendor");
    ValueEnforcer.notNull (vmName, "VmName");
    ValueEnforcer.notNull (osName, "OsName");
    ValueEnforcer.notNull (osVersion, "OsVersion");
    ValueEnforcer.notNull (osArch, "OsArch");
    ValueEnforcer.notNull (forkJvmArgs, "ForkJvmArgs");
    ValueEnforcer.notNull (libraryVersions, "LibraryVersions");
    forkJvmArgs = new CommonsArrayList <> (forkJvmArgs);
    libraryVersions = new CommonsLinkedHashMap <> (libraryVersions);
  }
}
