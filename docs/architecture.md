# Architecture

## Runtime boundary

The shared runtime is independent of the example CodeAssist Activity. It has no
Android imports: pass the installed native-library directory, trusted APK manifest
stream, Android SDK version, and supported ABI list explicitly.

```
Blood-DNA host build
  -> signed APK assets/blood/manifest.properties + jniLibs/arm64-v8a/libblood_program.so
  -> RNA verify + direct ProcessBuilder
  -> bounded stdout/stderr + exit/timeout diagnostic
```

A separate optional compiler executable `libblood.so` can check local source. It
is not the generated program. We intentionally do not call `blood run` on Android
until a supported execution strategy is demonstrated. A compiler writing an
executable into writable app storage does not make it runnable under Android's
target-SDK execution restrictions.

## Limits

- RNA expects the exact DNA v1 manifest and SHA-256; it checks ELF64, AArch64,
  ET_DYN, a file-backed executable entry point and Android linker64 interpreter.
- DNA v1 bounds: 16 MiB maximum artifact, 1–1024 program headers, every
  program header's file extent within the artifact even for empty segments;
  PT_LOAD filesz <= memsz. The ELF entry, PT_LOAD virtual address and
  memory size use the nonnegative signed 63-bit range (entry > 0).
  Zero-fill/BSS entry points are rejected; the entry must refer to
  executable file bytes.
- No shell interpolation or user-defined executable path.
- No on-device package compiler proof or standard-store deployment yet.
- No UID isolation beyond ordinary Android; a trusted native program can access
  whatever its app UID can. Timeout/output limits are operational controls, not
  a native-code sandbox.
- Direct child timeout: 15 seconds, then terminate/force; output capture at most
  64 KiB, with explicit truncation/incomplete diagnostics. Descendant process
  trees are not supervised; interruption is best effort.
- A signed APK is the trust boundary. Do not import or run third-party artifacts
  through this interface, even if they have a matching hash.

See [integration](artifact-integration.md) for host test and physical-device gate.
