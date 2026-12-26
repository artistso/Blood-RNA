# Architecture

## Shell app (CodeAssist project)

CodeAssist builds Java/Kotlin Android projects; bloodtype is not one.
So the shell is a normal Kotlin app that hosts the compiler:

- `MainActivity` — editor (`.blood` text), Run / Check / Test, output.
- Compiler binary at `jniLibs/arm64-v8a/libblood.so`
  (android-arm64 exe renamed; `android:extractNativeLibs="true"`).
- Invoke: `ProcessBuilder(nativeLibraryDir + "/libblood.so", "run", file)`
  with working dir in app storage, stdout/stderr to the output pane.
- Projects stored in app storage; sync to GitHub from the VM side.

## Why libblood.so

Android 10+ (W^X): apps cannot exec files in writable data dirs.
Files in nativeLibraryDir are executable. Packaging an exe as a
`.so` in jniLibs is the standard workaround (Termux, Node-on-Android
apps, etc. all do variants of this).

## Open questions

- Compiler binary size on android-arm64 (hello exe was 91 KB;
  compiler will be far larger — measure before promising).
- Does the compiler need its std-store on device? Likely yes:
  ship it in assets, unpack on first run.
- CodeAssist project choice: new BloodDNA project vs activity
  inside existing my-app. Steven's call.
