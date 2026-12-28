# Blood-RNA

The transcription layer. DNA generates; RNA executes. RNA is part of the
Plasma IV direction: one installation, separate compiler/runtime interfaces.

- **bloodtype** — fork of [anomalyco/blood](https://github.com/anomalyco/blood), upstream-tracking.
- **[Blood-DNA](https://github.com/artistso/Blood-DNA)** — host compiler/build product.
- **Blood-RNA** — validates and executes the packaged DNA program; optional local-source check.

## Status: v0.2 runtime interface candidate

The existing CodeAssist shell is a scaffold. The shared RNA runtime validates
the DNA v1 artifact before invoking the trusted APK-extracted native file.
The implementation has a JVM test entry point; this is not a claim of on-device
execution. See [integration and acceptance](docs/artifact-integration.md).

- **Run bundled** — runs a precompiled, trusted program shipped in the APK;
  it does **not** run the current editor contents.
- **Check source** — invokes separately packaged `libblood.so` to check the
  local project's `main.blood`, once a working on-device compiler exists.
  The compiler itself, standard store and Android source checking remain unproven.
- **Info** — shows ABI/API and package presence without claiming that presence
  proves execution.

No writable-directory or downloaded executable path. A hash checks bytes against
the installed APK manifest, not whether external code is safe. The process runs
under the host app UID; no native-code sandbox is claimed. Keep untrusted code and
sensitive browser data out of this bridge.

## Repository layout

```
runtime/src/main/java/com/artistso/blood/rna/BloodRuntime.java
runtime/src/test/java/com/artistso/blood/rna/BloodRuntimeTest.java
android/BloodActivity.kt
scripts/test-runtime.sh
```

Run the pure-JVM tests on a Linux host with JDK 17:

```sh
bash scripts/test-runtime.sh
```

Device acceptance remains: package the matching trusted DNA artifact + notices,
install on the Tab S10+, tap Run bundled and verify stdout and exit code. The
Android Activity is a CodeAssist integration example, not a standalone Gradle app.

MIT. Blood is MIT, Copyright (c) 2026 Anomaly. See [NOTICE.md](NOTICE.md).
