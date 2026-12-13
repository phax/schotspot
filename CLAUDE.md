# schotspot - notes for Claude

schotspot (SCHematron + hOTSPOT) measures the execution performance of a Schematron and finds its performance hotspots:
an end-to-end benchmark of the ISO skeleton and SchXslt2 (on request also SchXslt 1 for XSLT 1 and XSLT 2) on Saxon
and phoxtrot, and a per-expression profile per dispatch style. It only measures and reports; it never changes a Schematron and never creates test documents. The
README describes the measurement protocol; keep it in line with the code.

- Build: `mvn install` (JDK 21, `j21`). Parent `com.helger:parent-pom:3.2.0`; groupId `com.helger.schotspot`, modules
  `schotspot-bom`, `schotspot-result` (results, no engine), `schotspot-core` (measurement), `schotspot-cli` (picocli,
  shaded `target/schotspot-cli-full.jar`),
  packages `com.helger.schotspot.*`. Licence Apache 2.0, header "Philip Helger" (`src/etc/license-template.txt`;
  `python3 src/etc/add_license_headers.py` adds it to new Java files; other files need the XML/properties comment
  header, the licence plugin checks them).
- Dependency versions are properties in the root POM: ph-schematron 11.2.2-SNAPSHOT (a
  sibling SNAPSHOT may be used during development, installed locally with `mvn install` in the sibling checkout;
  releases need released versions), phoxtrot 0.6.1, ph-commons as used by
  ph-schematron.
- Module `schotspot-result` (package `com.helger.schotspot.result`, ph-commons only - never add an engine, Saxon or
  phoxtrot dependency there): the result model (`model`: `HotspotRunResult`, forks, iterations, profiles,
  `ResultStyle` / `ResultProcessor` / `ResultTarget` as plain ID + display name), `stats` (`SampleStatistics`), `json`
  (`HotspotResultJson`, `RunComparisonJson`; all names in `CSchotspotResult`), `analysis` (`ResultAnalyzer`),
  `compare`, `markdown`, `util`. `schotspot-core` only produces results: the engine enums map to
  the result model with `getAsResultStyle` / `getAsResultProcessor` / `getAsResultTarget`; `SvrlSummaryCreator`
  (needs the SVRL DOM), `EnvironmentInfoCreator` (needs Saxon) and `HotspotSettings.getAsRunSettingsInfo` stay in
  core. No renderings besides Markdown for now (user decision 2026-12-11).
- Result format: only non-derivable data is stored; statistics, warnings and verdicts are always recomputed from the
  raw fork data (`summary` and `warnings` in the JSON are convenience, the reader ignores them; `notes` are the
  non-derivable messages). Format version `CSchotspotResult.FORMAT_VERSION` - raise it on incompatible changes. A
  round trip must give the identical JSON (`HotspotResultJsonTest`; compare writer output, not a re-serialised
  parsed file - the JSON reader keeps numbers as written). Fixture
  `schotspot-result/src/test/resources/results/simple-quick.json`: a real `run --quick --forks 2` on the test
  Schematron, written with relative paths from `schotspot-core`; regenerate it when the format changes, it must
  contain no absolute or personal paths.
- Version handling as in ph-schematron / phase4: `CSchotspotVersion.BUILD_VERSION` / `BUILD_TIMESTAMP` (in
  `schotspot-result`, the lowest module) from the filtered `schotspot-version.properties`; `--version` prints them.
- Origin: the measuring parts of `../schopti` (playground project), copied and reworked, not a dependency.
- Saxon comes in through `ph-schematron-saxon` (ph-schematron decides its version, it is not in its BOM); the only
  direct use is `net.sf.saxon.Version` in `EnvironmentInfoCreator` (the Saxon jar has no Maven properties).
- Core packages: `model` (targets = dispatch style x processor), `schematron` (`SchematronModel`: read + preprocess),
  `svrl` (canonical SVRL, `SvrlSummaryCreator`), `bench` (harness, fork protocol),
  `profile` (`ExpressionProfiler`), `run` (`HotspotRunner`, settings, environment).
- Benchmark protocol (`bench`): `DefaultBenchmarkHarness` runs the forks one after the other, interleaved per round in
  alternating target order; `ProcessForkExecutor` starts `ForkMain` in a new JVM (same runtime and class path,
  `-Xms` = `-Xmx`, request and result as JSON files, timeout); `ForkWorkload` is the measurement inside a fork
  (setup, cold first pass with SVRL summaries, time-based warm-up until steady, measured iterations with GC before
  each, final output check). `InProcessForkExecutor` / `--no-fork` is for tests only.
- `IBenchmarkHarness` is the extension point for another harness (e.g. JMH, evaluated and not used - see README). A
  new harness must deliver the same `BenchmarkResult` (forks with iterations).
- A fork returns its `ForkResult` in the JSON form of the result library (`HotspotResultJson.getAsJson (ForkResult)`);
  `ForkJson` only has the request.
- Dispatch styles (`EDispatchStyle`): `iso`, `schxslt-xslt1` (SchXslt 1 XSLT 1.0, query binding `xslt` only, a mode
  per pattern like ISO), `schxslt` (SchXslt 1 XSLT 2.0, `xslt2` only, one traversal with `next-match` like SchXslt2),
  `schxslt2`, `pure-xslt` (XSLT generated in Java by ph-schematron, a mode per pattern like ISO). The default
  (`getAllDefault`, `isDefault`) is ISO + SchXslt2 only (user decision 2026-12-13); SchXslt 1 and pure-xslt are
  opt-in via `--style`, which takes the style IDs (converter in `SchotspotCli`). The pure-xslt resource is no
  `AbstractSchematronXSLTBasedResource`: the profiler takes its XSLT from
  `SchematronResourcePureXslt.getOrCompileXSLTProvider ()` (public since ph-schematron 11.2.2).
- `HotspotRunner` stores no warnings, only `notes` (what cannot be derived, e.g. a profile that failed with an
  exception); warnings come from `ResultAnalyzer`.
- Profiler (`profile`): runs the real XSLT of the style (`BenchmarkTarget (style, PHOXTROT).createEngineResource`,
  `getXSLTProvider ().getXSLTTransformer ()` = `PhoxtrotTransformer`) with phoxtrot expression tracing (S73, 0.6.1).
  `XsltProfileMapping` maps the generated XSLT DOM back to the preprocessed Schematron: rule template = template with an
  `svrl:fired-rule`, key mode + priority (unique in all styles), matched by `match` and the `test` texts of
  `svrl:failed-assert`/`successful-report` (an AVT: SchXslt2 doubles `{`/`}`; SchXslt 1 writes the text into a child
  `xsl:attribute name="test"`; compare without whitespace); rule let = `xsl:variable/@select`; assert =
  `xsl:when/@test` T (ISO) or `xsl:if/@test` `not(T)` (SchXslt 1 and 2), report
  `xsl:if/@test` T; schema/pattern let = global variable of that name. Equal expressions in a rule are told apart by
  evaluation order. If no rule agrees in all tests, the rule with the same context and test count that agrees in most
  (at least half) is taken and the tests come from the XSLT by position, with a run note for each difference (EN 16931
  CII 1.3.17 defines the abstract pattern parameter `CII-SR-282` twice; the Java preprocessor and the XSLT pipelines
  use different values). `ProfilingTraceListener` books exclusive cost with a frame stack: mapped calls always get
  their own item, unmapped calls (pipeline) only if no booked call encloses them; pipeline matches are booked without
  their mode (ISO traverses once per pattern). The DOM-compiled stylesheet has no line numbers (all 0).
- Verified (2026-12-11) against the real-world Schematrons of the schopti corpus
  (`../schopti/schopti-testfiles/src/main/resources/external/corpus`: EN 16931 UBL/CII, Peppol BIS, XRechnung, EHF
  Order, SimplerInvoicing, Peppol T111): every Schematron expression is mapped on both styles. Factur-X runs on ISO
  only (SchXslt2 rejects the undeclared `xs`). ISO drops `sch:group` (its rules are "not in the generated XSLT").
  Verified again 2026-12-13 for SchXslt 1 (`schxslt` on the `xslt2` sets including Factur-X, `schxslt-xslt1` on
  SimplerInvoicing): every expression mapped, only the known `CII-SR-282` note.
- Warm-up (verified 2026-12-11 on EN 16931 UBL, 19 documents): without a GC before every warm-up iteration the steady
  state was never reached and the measured iterations still drifted by 40 %; the JIT needs about 15-20 s on such a
  workload, hence the default of up to 20 warm-up iterations and the trend check. SchXslt2 setup in a fresh JVM takes
  16-23 s there (ISO about 1 s).
- Benchmarks on the development machine are noisy (5-30 %); the warnings in the report exist for that reason. Do not
  run benchmarks while another build runs; run long benchmarks from a copy of the shaded jar (Eclipse may rebuild
  `target/classes`).
- Reports mask every value with `MarkdownHelper` (`getText`/`getCode` outside tables, `getTableText`/`getTableCode` in
  table cells). Never write a value or a backtick span by hand.
- Tests: JUnit 4. Tests run the benchmark in this JVM with tiny iterations (mechanics only); `ForkWorkloadTest`
  starts one real fork; `RunResultIntegrationTest` checks the result library on real data. The test Schematron
  `simple/orders.sch` exists in both modules (core and cli); the Docker image downloads the core copy from the release
  tag for its AOT training run - moving or renaming it breaks the image build. `simple/orders-xslt1.sch` (core only)
  is the same in XPath 1.0 with query binding `xslt`, for `schxslt-xslt1`.
- Docker image `phelger/schotspot` (pattern of kaltblut): `schotspot-cli/Dockerfile` (Temurin 25 JRE, working
  directory `/data`) built with `docker/build-all.sh [version]` (released versions only; the default version is a
  constant in the script - bump it on release). The Dockerfile (build argument `VERSION`, required) always downloads
  `schotspot-cli-<version>-shaded.jar` from the GitHub release of the tag `schotspot-parent-pom-<version>`, so that
  asset must be attached to every release. Never build an image from the local `target/`. The CVE mitigation
  `-XX:-UseBASE64Intrinsics` is set with `JDK_JAVA_OPTIONS`, so that the forked JVMs get it too. The client JVM uses
  40 % of the container memory (Min/MaxRAMPercentage) because every fork gets the same heap. The AOT training run
  (`-XX:AOTCacheOutput`, `run --quick --no-fork`) must use the same JVM options as the `ENTRYPOINT`. Verified
  2026-12-11 with a local-only variant (COPY instead of ADD, not pushed): build, `--version`, forked run under
  `--memory 2g` as non-root user.
- `examples/`: `run-peppol-example.sh` (uses the locally built `schotspot-cli/target/schotspot-cli-full.jar` from a
  copy, `--full` for the full measurement, further options passed through, results in the ignored
  `examples/results/`). `examples/peppol-bis-billing-2026.11/` holds unchanged third-party copies (Peppol BIS Billing
  2026.11 Schematron and 4 valid invoices from phive-rules, provenance in `examples/README.md`); never edit them and
  keep them excluded from the licence check (root POM, `combine.children="append"`).
- Release notes: "News and noteworthy" in `README.md`.
