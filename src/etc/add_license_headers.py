#!/usr/bin/env python3
#
# Copyright (C) 2026 Philip Helger (www.helger.com)
# philip[at]helger[dot]com
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#         http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

"""Prepend the Apache licence header to every Java source of this project that does not have one yet."""
import os
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
with open(os.path.join(ROOT, 'src', 'etc', 'license-template.txt'), encoding='utf-8') as f:
    LINES = f.read().rstrip('\n').split('\n')
HEADER = '/*\n' + ''.join((' * ' + l).rstrip() + '\n' for l in LINES) + ' */\n'
for sDir, _, aFiles in os.walk(ROOT):
    if '/target' in sDir or '/.git' in sDir:
        continue
    for sFile in aFiles:
        if sFile.endswith('.java'):
            sPath = os.path.join(sDir, sFile)
            with open(sPath, encoding='utf-8') as f:
                s = f.read()
            if not s.startswith('/*\n * Copyright'):
                with open(sPath, 'w', encoding='utf-8', newline='\n') as f:
                    f.write(HEADER + s)
