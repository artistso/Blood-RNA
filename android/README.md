# android/

`BloodActivity.kt` — CodeAssist integration shell candidate v0.2.
It requires the shared runtime source
`runtime/src/main/java/com/artistso/blood/rna/BloodRuntime.java`.
Copy that file into your app's matching Java package or depend on a module
containing it. Keep the original Activity package if integrating into my-app.

For the first packaged-program test:

1. Obtain the matching trusted DNA v1 build output.
2. Copy `libblood_program.so` to `app/src/main/jniLibs/arm64-v8a/`.
3. Copy its `manifest.properties` to `app/src/main/assets/blood/`; include
   the DNA and upstream MIT/third-party notice files under `assets/blood/licenses/`.
4. Ensure Android extracts native files on installation and does not strip or
   otherwise modify this PIE. See [integration](../docs/artifact-integration.md).
5. Build/install the APK on the Tab S10+ (Android API 28+), then tap **Run bundled**.

There is no APK or on-device execution proof in this repo. The compiler
`libblood.so` and its local source checking are distinct, unproven paths.
Run bundled requires no compiler on the tablet. Never execute files from
downloads or writable app directories.
