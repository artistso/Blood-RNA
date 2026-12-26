# Blood-RNA

The transcription layer. DNA is the source of truth; RNA carries the
message to the ribosome and gets protein built. Blood-RNA carries
Blood-DNA output onto the tablet and executes it.

## The three repos

- **bloodtype** — fork of anomalyco/blood (MIT), upstream-tracking.
- **Blood-DNA** — the compiler product. Generates.
- **Blood-RNA** (this repo) — runtime bridge, Android shell app,
  editor/runner, extensions. Executes.

## What lives here

- **Android shell app** — Kotlin app built in CodeAssist on the tablet.
  Editor for `.blood` files, check/test/run buttons, output pane.
- **Runtime bridge** — the Blood compiler binary cross-compiled for
  android-arm64, packaged as `jniLibs/arm64-v8a/libblood.so` and
  invoked via ProcessBuilder. Android 10+ W^X blocks exec from
  writable app dirs; nativeLibraryDir exec is the known workaround.
- **Extensions** — std/package additions that are device-facing:
  sensors, files, UI glue.

## Status

Scaffold, 2026-12-26. Proven so far (Blood-DNA side): blood 0.0.24
compiles hello to a 91 KB aarch64 PIE ELF for Android in 6.6 s.
Not yet proven: compiler binary itself on-device, shell app, exec
from jniLibs on the Tab S10+.

Fallback if native exec is blocked on device: Termux runs the
compiler CLI, CodeAssist edits `.blood` files.

MIT. Upstream Blood is MIT, Copyright (c) 2026 Anomaly.
