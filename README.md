# schotspot

**schotspot** (**SCH**ematron + h**OTSPOT**) measures the **execution performance** of a Schematron and finds its
**performance hotspots**.

Give it a Schematron and one or more XML documents. It tells you

1. **how fast the validation really is** on each supported engine combination - the ISO Schematron skeleton and
   SchXslt2, each on Saxon HE and on phoxtrot - measured with the practices of serious JVM benchmarking, so that you
   can choose the engine for your use case, and
2. **where the time goes inside the Schematron**: every rule context, rule variable and assert/report test with its
   evaluations, deterministic work (phoxtrot steps), time and allocation, for both dispatch styles.

Every run is written as a structured JSON result (the raw measurements, the derived statistics and the environment) plus
a Markdown report. Two results can be compared - for example before and after a change of the Schematron, or of a
library version - and the comparison says which differences are significant and which are noise.

schotspot only measures and reports. It does not change the Schematron and does not create test documents.

## Quick start

Requires Java 21. Build with `mvn install`; the runnable jar is `schotspot-cli/target/schotspot-cli-full.jar`.

```
# Full measurement: 4 targets x 3 forks (EN 16931 with 19 invoices: about 7 minutes)
java -jar schotspot-cli-full.jar run rules.sch invoice1.xml invoice2.xml

# Quick overview (1 fork, short iterations) of one combination only
java -jar schotspot-cli-full.jar run --quick --style schxslt2 --processor saxon rules.sch documents/

# Compare two runs; exit code 1 if a target became significantly slower
java -jar schotspot-cli-full.jar compare --fail-on-regression baseline.json current.json

# Re-create the Markdown report of a result
java -jar schotspot-cli-full.jar report result.json
```

`run` writes `<schematron>-<timestamp>.json` and `.md` into `schotspot-results/` (`-o DIR`, `--name NAME`).

[`examples/`](examples/README.md) contains the Peppol BIS Billing 2026.11 Schematron with four example invoices and the
script `examples/run-peppol-example.sh`, which analyses them with the locally built client.
Directories given as documents are searched recursively for `*.xml`.

## Command line

```
java -jar schotspot-cli-full.jar COMMAND [OPTIONS] [PARAMETERS]
```

| Command | Purpose |
|---|---|
| `run` | Benchmark and profile a Schematron, write the result as JSON and Markdown |
| `compare` | Compare a result with a baseline result |
| `report` | Re-create the Markdown report of a JSON result |
| `help [COMMAND]` | Print the usage of the client or of a command |

`-h` / `--help` and `-V` / `--version` work on the client and on every command. Without a command the usage is printed
(exit code 2).

### `run`

```
java -jar schotspot-cli-full.jar run [OPTIONS] SCHEMATRON XML...
```

| Parameter | Description |
|---|---|
| `SCHEMATRON` | The Schematron file. |
| `XML...` | One or more documents to validate: files or directories (searched recursively for `*.xml`, sorted by path). |

| Option | Default | With `--quick` | Description |
|---|---:|---:|---|
| `-o`, `--out DIR` | `schotspot-results` | | The output folder (created if needed). |
| `--name NAME` | Schematron base name + `-yyyyMMdd-HHmmss` | | The base name of the output files `NAME.json` and `NAME.md`. |
| `--quick` | | | Quick overview with the values of the column "With `--quick`". Less reliable numbers. |
| `--style STYLE` | all | | The dispatch styles to measure: `iso`, `schxslt2`. Comma separated or repeated. |
| `--processor PROCESSOR` | all | | The XSLT processors to measure: `saxon`, `phoxtrot`. Comma separated or repeated. |
| `--no-benchmark` | | | Skip the end-to-end benchmark (only profile). |
| `--no-profile` | | | Skip the per-expression profile (only benchmark). |
| `--forks N` | 3 | 1 | Forks (fresh JVMs) per target. |
| `--warmup N` | 5 | 2 | Minimum warm-up iterations. |
| `--max-warmup N` | 20 | 4 | Maximum warm-up iterations if the times are not steady. |
| `--iterations N` | 10 | 5 | Measured iterations per fork. |
| `--iteration-ms MS` | 1000 | 500 | Minimum duration of an iteration. |
| `--heap-mb MB` | maximum heap of the calling JVM | | Heap of the forked JVMs (`-Xms` and `-Xmx`). |
| `--jvm-arg ARG` | | | An additional argument of the forked JVMs, e.g. `--jvm-arg=-XX:+UseParallelGC`. Repeatable. |
| `--fork-timeout-min MIN` | 60 | | Timeout of one forked JVM in minutes. |
| `--no-fork` | | | Run the benchmark in the calling JVM (debugging only - the numbers are not comparable). |
| `--profile-warmup-ms MS` | 5000 | 1000 | Minimum warm-up of the profile. |
| `--profile-rounds N` | 3 | 1 | Measured rounds of the profile. |

An explicitly given value wins over the `--quick` value. The values of `--style` and `--processor` are case-insensitive.
`--no-benchmark` together with `--no-profile` is rejected.

### `compare`

```
java -jar schotspot-cli-full.jar compare [OPTIONS] BASELINE CURRENT
```

| Parameter / Option | Description |
|---|---|
| `BASELINE` | The JSON result of the baseline run. |
| `CURRENT` | The JSON result of the current run. |
| `-o`, `--out FILE` | Write the comparison as Markdown to `FILE` and as JSON next to it (same name, extension `.json`). Default: print the Markdown. |
| `--fail-on-regression` | Exit with code 1 if a target is significantly slower. |

### `report`

```
java -jar schotspot-cli-full.jar report [OPTIONS] RESULT
```

| Parameter / Option | Description |
|---|---|
| `RESULT` | The JSON result of `run`. |
| `-o`, `--out FILE` | Write the Markdown to `FILE`. Default: print it. |

### Exit codes

| Code | Meaning |
|---:|---|
| 0 | Success |
| 1 | An expectation was not met: `compare --fail-on-regression` found a significantly slower target |
| 2 | Invalid command line, including no XML documents found, an invalid setting value, or `--no-benchmark` with `--no-profile` |
| 3 | A file does not exist or cannot be read, or another technical error |

## What is measured

### End-to-end benchmark

The real pipelines of ph-schematron (`SchematronEngineFactory`) validate the documents. A **target** is a dispatch style
(`iso`, `schxslt2`) on an XSLT processor (`saxon`, `phoxtrot`); `--style` and `--processor` select a subset.

| Aspect | How |
|---|---|
| Isolation | Every target runs in fresh JVMs (forks) with the same Java runtime and class path, `-Xms` = `-Xmx` (default: the heap of the calling JVM, `--heap-mb`), plus `--jvm-arg`s. Forks never run in parallel. |
| Interleaving | Fork round *n* runs every target once, in alternating order, so that a drift of the machine (thermal throttling, background load) does not favour one target. |
| Unit | A *pass*: every document validated once from its file (XML parsing by the processor included, as in real use). |
| Warm-up | Time-based iterations (at least `--iteration-ms`, repeating passes) until the last 3 iterations differ by at most 5 % and their median by at most 5 % from the 3 before (no trend) - at least `--warmup`, at most `--max-warmup` iterations. Not reaching the steady state is reported. |
| Measurement | `--iterations` iterations per fork, each at least `--iteration-ms` long. A garbage collection runs before every iteration (warm-up and measured). The value of an iteration is the time of one pass; per document times are recorded too. |
| Cold numbers | Setup (Schematron to XSLT and compilation) and the first pass in a new JVM - what a single validation in a new process costs. |
| Statistics | Median, distribution-free 99 % confidence interval of the median, MAD, mean, standard deviation, min, max over all measured iterations of all forks; the spread of the fork medians; the share of garbage collection; allocated bytes per pass (all threads). |
| Correctness | The canonical SVRL of every document is recorded in the first pass and checked again after the measurement. All targets must report the same failed asserts and successful reports; targets of the same style must produce the same SVRL. A runtime error of a validation is a legitimate outcome and is measured like any other. |

| Setting | Default | `--quick` |
|---|---:|---:|
| Forks per target | 3 | 1 |
| Warm-up iterations (min - max) | 5 - 20 | 2 - 4 |
| Measured iterations per fork | 10 | 5 |
| Minimum iteration duration | 1000 ms | 500 ms |
| Profile warm-up | 5000 ms | 1000 ms |
| Profile measured rounds | 3 | 1 |

Two targets (or two runs) differ **significantly** only if the confidence intervals of their medians do not overlap.
The report warns about everything that makes the numbers less reliable: a warm-up without steady state, a confidence
interval wider than +/- 5 %, fewer iterations than needed for a 99 % interval, measured iterations that still drift
(first against second half by more than 5 %), forks that differ by more than 5 %, more than 10 % garbage collection,
differing outputs. Benchmarks on a desktop machine are noisy; for decisions use a quiet machine.

### Hotspots (per-expression profile)

The profiler evaluates the preprocessed Schematron on phoxtrot the way the dispatch style applies it, and measures every
rule context, rule `let` and assert/report test:

- **ISO skeleton**: every pattern traverses the document on its own; per node the first matching rule of the pattern
  fires, the later rules of that pattern are not matched.
- **SchXslt2**: one traversal for all patterns; per node every rule of every pattern is matched in document order, the
  first matching rule of a pattern fires, later matching rules of the same pattern are suppressed (their contexts are
  still evaluated). Rules of a `sch:group` always fire.

Per expression: evaluations, phoxtrot steps (the deterministic measure of the work, equal in every run), time and
allocated bytes (median of the measured rounds), how often it was true. The report lists the most expensive rules and
expressions.

The profile is an emulation, so it is checked against a real pipeline of the same style (the Saxon target if it ran,
otherwise any target of the style, otherwise a single Saxon validation): per document it must report the same failed
asserts and successful reports. Only then do its numbers describe the real validation; the report says so either way.
Global and pattern `let`s are evaluated lazily, so their cost counts with the first expression that uses them.

Not supported by the profiler (reported per Schematron): phases (all patterns are evaluated), `@documents` of patterns,
`@visit-each`, rule `let`s with element content.

## Comparing runs

The JSON result contains everything needed for a comparison: the Schematron and document digests, the environment
(Java, OS, processors, fork JVM arguments, versions of ph-schematron, phoxtrot, Saxon, SchXslt2), the settings, every
iteration of every fork, and the profiles. `compare` reports

- differences between the runs other than the measurements (Schematron, documents, environment, settings),
- per target the change of the median and the verdict `faster`, `slower` or `no-significant-change`,
- documents whose results changed,
- per dispatch style the change of the total phoxtrot steps and the expressions whose steps changed most (matched by
  pattern, rule, kind and position).

The comparison is written as Markdown and JSON; `--fail-on-regression` makes it usable in CI.

The result model, its JSON format, the derived statistics and warnings, the comparison and the Markdown reports are the
module `schotspot-result`, which depends on ph-commons only, so that results can be read, analysed and compared without
any Schematron or XSLT engine.

The result format:

- One JSON object per run with a `formatVersion` (currently 1); the reader rejects unknown versions. All names are in
  `CSchotspotResult`. All times are nanoseconds, all sizes bytes.
- Only data that cannot be derived is the truth: every iteration of every fork, the output of every document, the
  profiles. The `summary` objects (statistics) and `warnings` are written for convenience and ignored by the reader;
  they are recomputed from the raw data (`ResultAnalyzer`, thresholds configurable), so a result can be analysed again
  with other thresholds. `notes` keeps the messages of a run that cannot be derived (e.g. a profile that failed).
- The Schematron and the documents are identified by their SHA-256, so that runs can be matched even if files moved.

## Docker

`schotspot-cli/Dockerfile` builds an image with the command line client (Eclipse Temurin 25 JRE); the arguments of
`docker run` after the image name are passed to the client. Mount the files to work on to `/data`, the working
directory of the image; the results are written to `/data/schotspot-results` by default:

```shell
docker run --rm -v "$PWD:/data" phelger/schotspot run --quick rules.sch documents/
docker run --rm -v "$PWD:/data" phelger/schotspot compare baseline.json current.json
```

Only files below the mounted folder are visible, and output directories must be inside it too. The exit code of the
client is the exit code of `docker run`.

The benchmark runs its forked JVMs inside the container. The client JVM takes at most 40 % of the memory limit of the
container, and every fork gets the same heap (`-Xms` = `-Xmx`, or `--heap-mb`), so that both together stay within the
limit. For comparable numbers give the container fixed resources (`--cpus`, `--memory`) and run nothing else on the
host. The JVMs print `NOTE: Picked up JDK_JAVA_OPTIONS` - that variable disables the HotSpot Base64 intrinsic as
mitigation for CVE-2026-114938 in every JVM, forks included.

`docker/build-all.sh [version]` (run from `docker/`) builds the image `phelger/schotspot` of a released version for
linux/amd64 and linux/arm64 and pushes it, tagged `<version>` and `latest`; without the parameter, the version set in
the script is used. The `Dockerfile` (build argument `VERSION`, required) always downloads
`schotspot-cli-<version>-shaded.jar` from the GitHub release of the tag `schotspot-parent-pom-<version>`. A local build
is never used, so that no local files end up in the image. Pushing needs a `docker login` first. The image contains an
AOT cache of JDK 25 for the client JVM (created by a training run on the test Schematron of the release when the image
is built); the forked benchmark JVMs do not use it, so the cold numbers are those of a plain JVM.

## Use as a library

```xml
<dependency>
  <groupId>com.helger.schotspot</groupId>
  <artifactId>schotspot-core</artifactId>
  <version>x.y.z</version>
</dependency>
```

The BOM `com.helger.schotspot:schotspot-bom` manages the versions of all modules. To only read, analyse and compare
results, `schotspot-result` is enough.

```java
final HotspotSettings aSettings = new HotspotSettings ().setQuick (false);
aSettings.setStyles (new CommonsArrayList <> (EDispatchStyle.SCHXSLT2));
final HotspotRunResult aResult = new HotspotRunner ().run (aSchematronFile, aXmlFiles, aSettings, null);
HotspotResultJson.writeToFile (aResult, new File ("result.json"));
final ICommonsList <String> aWarnings = new ResultAnalyzer ().getAllWarnings (aResult);
final String sReport = HotspotMarkdownWriter.getAsMarkdown (aResult);
final RunComparison aComparison = RunComparator.compare (HotspotResultJson.readFromFile (aBaselineFile), aResult);
```

The version is available as `CSchotspotVersion.BUILD_VERSION` and `BUILD_TIMESTAMP`; `schotspot --version` prints
them.

Modules:

- `schotspot-result` - the results without any engine: model, statistics (`stats`), JSON (`json`), warnings and
  fidelity check (`analysis`), comparison (`compare`), Markdown (`markdown`)
- `schotspot-core` - the measurement: benchmark harness (`bench`), profiler (`profile`), run orchestration (`run`); it
  produces the results of `schotspot-result`
- `schotspot-cli` - the command line client (picocli), with the shaded `schotspot-cli-full.jar` and the `Dockerfile`
- `schotspot-bom` - the bill of materials

## Why not JMH?

[JMH](https://github.com/openjdk/jmh) is the reference harness for JVM micro benchmarks. It was evaluated and is not used
for now:

- JMH benchmarks are generated at build time by an annotation processor and get their parameters as strings. Here the
  workload (the Schematron and the documents) is only known at run time and the set of targets is chosen per run.
- What this tool needs besides the timing loop is not part of JMH: steady state detection of the warm-up, per document
  times, the output check of every target, cold setup and first-pass numbers, the profile and its fidelity check.
- The workload is coarse (milliseconds to seconds per pass, not nanoseconds), so the JMH machinery against JIT effects
  on tiny methods (blackholes, loop unrolling control) has little to protect.
- JMH is licensed GPLv2 with the Classpath Exception, this project Apache 2.0.

The harness is behind the interface `IBenchmarkHarness`: a JMH based implementation only has to deliver the same
`BenchmarkResult` (forks with their iterations), and reports, JSON and comparisons work unchanged.

## News and noteworthy

v0.1.0 - work in progress

* Initial version: end-to-end benchmark of the ISO skeleton and SchXslt2 on Saxon and phoxtrot in forked JVMs with
  steady-state warm-up, per-expression profile for both dispatch styles with a fidelity check, JSON results, Markdown
  reports and the comparison of runs
* The result model, JSON format, statistics, warnings, comparison and Markdown reports are the module
  `schotspot-result`, without any Schematron or XSLT engine
* Added the version constants `CSchotspotVersion.BUILD_VERSION` and `BUILD_TIMESTAMP`; `--version` prints them
* Added the example `examples/run-peppol-example.sh` (Peppol BIS Billing 2026.11 with four example invoices)
* Added the Docker image `phelger/schotspot` of the command line client (`schotspot-cli/Dockerfile`, built with
  `docker/build-all.sh`)
