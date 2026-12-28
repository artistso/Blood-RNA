# Roadmap

## v0.1 — scaffold (2026-12-26)
- [x] Repo roles set: DNA generates, RNA executes
- [x] Host Android-arm64 hello build documented in Blood-DNA.
- [x] CodeAssist shell source provided.

## v0.2 — packaged runtime candidate
- [x] Shared runtime interface and CodeAssist entry points.
- [x] Exact DNA v1 manifest, hash, Android ELF/ABI/API checks.
- [x] Bounded child execution, explicit exit, timeout and output diagnostics.
- [x] Pure-JVM test entry point.
- [ ] Build a signed APK with the exact trusted DNA binary and manifest.
- [ ] Tab S10+ physical acceptance: hello stdout and exit 0.

## v0.3 — compiler on device
- [ ] Cross-compile the compiler itself; measure size.
- [ ] Package required standard store and validate local-source check.
- [ ] Establish a supported, isolated execution strategy for newly compiled code.

## Later
- [ ] Syntax highlighting and inline diagnostics.
- [ ] Plasma IV integration through the shared runtime API.
- [ ] Device extensions: files, sensors, UI with explicit permission policy.
