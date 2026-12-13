#!/bin/bash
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

# Example: analyses the Peppol BIS Billing 2026.11 Schematron on the example invoices in
# peppol-bis-billing-2026.11/xml with the locally built command line client.
#
# Build the client first (JDK 21 or later), in the root folder of the repository:
#   mvn install
#
# Usage: run-peppol-example.sh [--full] [further options of "schotspot run"]
#   --full   full measurement (3 forks per target, several minutes) instead of the quick overview
#            (1 fork per target, about half a minute)
#   Further options are passed to "schotspot run", e.g. "--style iso" or "--processor saxon".
#
# The result is written to results/ next to this script: peppol-<mode>.json (for comparisons) and
# peppol-<mode>.md (the report).

set -e

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
REPO_DIR=$(cd "$SCRIPT_DIR/.." && pwd)
JAR="$REPO_DIR/schotspot-cli/target/schotspot-cli-full.jar"
EXAMPLE_DIR="$SCRIPT_DIR/peppol-bis-billing-2026.11"

if [ ! -f "$JAR" ]; then
  echo "The command line client $JAR does not exist - run 'mvn install' in $REPO_DIR first" >&2
  exit 2
fi

JAVA_VERSION=$(java -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java.specification.version = //p')
if [ -z "$JAVA_VERSION" ] || [ "$JAVA_VERSION" -lt 21 ]; then
  echo "Java 21 or later is required (found: ${JAVA_VERSION:-none})" >&2
  exit 2
fi

MODE=quick
MODE_OPTION=--quick
if [ "$1" = "--full" ]; then
  MODE=full
  MODE_OPTION=
  shift
fi

# Run from a copy of the JAR, so that a build in parallel (e.g. the IDE) cannot change it during the run
JAR_COPY=$(mktemp "${TMPDIR:-/tmp}/schotspot-cli.XXXXXX")
trap 'rm -f "$JAR_COPY"' EXIT
cp "$JAR" "$JAR_COPY"

java -jar "$JAR_COPY" run $MODE_OPTION \
  -o "$SCRIPT_DIR/results" \
  --name "peppol-$MODE" \
  --style iso --processor saxon \
  "$@" \
  "$EXAMPLE_DIR/PEPPOL-EN16931-UBL.sch" \
  "$EXAMPLE_DIR/xml"

echo
echo "Compare two results, e.g. before and after a change of the Schematron:"
echo "  java -jar $JAR compare baseline.json $SCRIPT_DIR/results/peppol-$MODE.json"
