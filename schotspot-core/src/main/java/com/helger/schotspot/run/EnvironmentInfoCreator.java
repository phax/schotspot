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

import java.io.InputStream;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.rt.NonBlockingProperties;
import com.helger.base.rt.PropertiesHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.io.resource.ClassPathResource;
import com.helger.schotspot.CSchotspotVersion;
import com.helger.schotspot.result.CSchotspotResultVersion;
import com.helger.schotspot.result.model.EnvironmentInfo;

import net.sf.saxon.Version;

/**
 * Creates the {@link EnvironmentInfo} of the running JVM, with the versions of the libraries that
 * influence the measurements.
 *
 * @author Philip Helger
 */
@Immutable
public final class EnvironmentInfoCreator
{
  private EnvironmentInfoCreator ()
  {}

  /**
   * @return The version from the Maven <code>pom.properties</code> of the artifact on the class
   *         path, or {@link EnvironmentInfo#UNKNOWN}.
   */
  @NonNull
  private static String _getMavenVersion (@NonNull final String sGroupID, @NonNull final String sArtifactID)
  {
    final InputStream aIS = ClassPathResource.getInputStream ("META-INF/maven/" +
                                                              sGroupID +
                                                              "/" +
                                                              sArtifactID +
                                                              "/pom.properties",
                                                              EnvironmentInfoCreator.class.getClassLoader ());
    if (aIS == null)
      return EnvironmentInfo.UNKNOWN;
    final NonBlockingProperties aProps = PropertiesHelper.loadProperties (aIS);
    final String ret = aProps == null ? null : aProps.get ("version");
    return ret == null ? EnvironmentInfo.UNKNOWN : ret;
  }

  @NonNull
  private static String _getProperty (@NonNull final String sName)
  {
    final String ret = System.getProperty (sName);
    return ret == null ? EnvironmentInfo.UNKNOWN : ret;
  }

  /**
   * @param aForkJvmArgs
   *        The JVM arguments of the forks. May be <code>null</code> if nothing is forked.
   * @return The environment of this JVM. Never <code>null</code>.
   */
  @NonNull
  public static EnvironmentInfo createCurrent (@Nullable final List <String> aForkJvmArgs)
  {
    final ICommonsOrderedMap <String, String> aVersions = new CommonsLinkedHashMap <> ();
    aVersions.put ("schotspot", CSchotspotVersion.BUILD_VERSION);
    aVersions.put ("schotspot-result", CSchotspotResultVersion.BUILD_VERSION);
    aVersions.put ("ph-schematron", _getMavenVersion ("com.helger.schematron", "ph-schematron-api"));
    aVersions.put ("phoxtrot", _getMavenVersion ("com.helger.phoxtrot", "phoxtrot-xslt"));
    // The Saxon jar contains no Maven properties
    aVersions.put ("Saxon-HE", Version.getProductVersion ());
    aVersions.put ("SchXslt2", _getMavenVersion ("name.dmaus.schxslt", "schxslt2"));
    aVersions.put ("ph-commons", _getMavenVersion ("com.helger.commons", "ph-base"));
    return new EnvironmentInfo (_getProperty ("java.version"),
                                _getProperty ("java.vendor"),
                                _getProperty ("java.vm.name"),
                                _getProperty ("os.name"),
                                _getProperty ("os.version"),
                                _getProperty ("os.arch"),
                                Runtime.getRuntime ().availableProcessors (),
                                aForkJvmArgs == null ? new CommonsArrayList <> () : new CommonsArrayList <> (aForkJvmArgs),
                                aVersions);
  }
}
