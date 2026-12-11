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
package com.helger.schotspot.bench;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.schotspot.result.model.ForkResult;

/**
 * Runs every fork in this JVM. The forks then share heap and JIT state with each other and with
 * everything that ran before, so the numbers are not comparable - for tests and debugging only.
 *
 * @author Philip Helger
 */
@Immutable
public final class InProcessForkExecutor implements IForkExecutor
{
  @NonNull
  public ForkResult execute (@NonNull final ForkRequest aRequest)
  {
    return ForkWorkload.run (aRequest);
  }
}
