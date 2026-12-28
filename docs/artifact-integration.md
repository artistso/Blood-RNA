# DNA → RNA integration, v1

This is a trusted, host-compiled program proof, not on-device self-hosting.
The producer is [Blood-DNA artifact contract](https://github.com/artistso/Blood-DNA/blob/6027516486814a793c0be17572b9ea250c70b68b/docs/artifact-contract.md)
(2026-12-28). Pin the artifact and contract version rather than relying on a
moving branch.

## Package the exact bytes

The DNA build output contains `libblood_program.so`, `manifest.properties`,
a build report and license/notice files. The executable name is for native
APK packaging, not a JNI library. Never use System.loadLibrary for it.

| DNA output | Android app source |
|---|---|
| libblood_program.so | app/src/main/jniLibs/arm64-v8a/libblood_program.so |
| manifest.properties | app/src/main/assets/blood/manifest.properties |
| LICENSE, NOTICE.md, licenses/ | app/src/main/assets/blood/licenses/ (preserve them all) |

Use an arm64-v8a APK, minSdk 28+, and extracted native libraries. With modern
Android Gradle Plugin (Kotlin DSL), the relevant app configuration is:

```kotlin
android {
    // Keep the existing applicationId and target SDK.
    defaultConfig {
        minSdk = 28
        ndk { abiFilters += "arm64-v8a" }
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true // extract native files on install
            keepDebugSymbols += "**/libblood_program.so" // don't strip DNA bytes
        }
    }
}
```

If using CodeAssist or older build tooling, ensure the merged manifest has
`android:extractNativeLibs="true"` and verify the APK entry's SHA-256 against
DNA's manifest. Tooling names vary. Never regenerate a manifest to bless
unexpected stripping or changing of the trusted binary.

Keep the source below as an independent source root or copy the Java file into
the existing app's matching package:

```text
runtime/src/main/java/com/artistso/blood/rna/BloodRuntime.java
```

For Kotlin integrations (call in a background worker, not the UI thread):

```kotlin
val artifact = context.assets.open(BloodRuntime.MANIFEST_ASSET).use {
    BloodRuntime.verify(
        File(context.applicationInfo.nativeLibraryDir),
        it,
        Build.VERSION.SDK_INT,
        Build.SUPPORTED_ABIS
    )
}
val workDir = File(context.filesDir, "blood/bundled-program").apply { mkdirs() }
val result = BloodRuntime.runPackaged(artifact, workDir)
val diagnostic = result.diagnostic()
```

The caller must use the installed APK asset and nativeLibraryDir. Do not pass a
download directory, a user-selected manifest, a remote artifact, or an arbitrary
working directory. In Plasma IV, keep this capability inaccessible to web pages,
JavaScript bridges and exported Android activities. Native trusted demo code
runs with the app UID; no general sandbox. A process name alone does not create
UID isolation.

## Verification gates

1. Host runtime: `bash scripts/test-runtime.sh`. Tests exercise strict manifest
   parsing, platform checks, hash, synthetic ELF validation (16 MiB artifact
   cap, 1024 headers, all segment file extents, signed-safe address fields,
   valid file-backed executable entry and PT_LOAD filesz <= memsz),
   package-path rejection,
   tamper rejection, bounded stdout/stderr, nonzero exit and process termination.
   Synthetic ELF fixtures are **not** run.
2. APK build: inspect the entry bytes and manifest; ensure native extraction and
   package notices. No local APK project is included in this RNA repo.
3. Device: install signed package, tap Run bundled, capture the real compiler
   version, SHA-256, stdout `hello from hello` and exit 0, plus API/ABI and APK
   version. Validate relaunch, missing artifact and timeout separately.
4. Only after physical-device success say "RNA executes DNA output on Tab S10+".

The optional compiler itself (`libblood.so`) is a separate unproven artifact.
An on-device check path is provided, not an assertion that the CLI or std-store
already works. Do not enable runtime execution of locally generated binaries
from writable app dirs or claim general secure execution.
