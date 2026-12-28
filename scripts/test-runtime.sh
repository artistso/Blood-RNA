#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac --release 8 -d "$out" \
  "$root/runtime/src/main/java/com/artistso/blood/rna/BloodRuntime.java" \
  "$root/runtime/src/test/java/com/artistso/blood/rna/BloodRuntimeTest.java"
java -cp "$out" com.artistso.blood.rna.BloodRuntimeTest
