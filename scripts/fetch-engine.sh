#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p app/libs
p=app/libs/sherpa.aar
hash=ad052d51309f2d4caa688fe2394192e844223d7a861eae974429563df9416c7e
check() { printf '%s  %s\n' "$hash" "$1" | sha256sum -c -; }
if ! check "$p" 2>/dev/null; then
  trap 'rm -f "$p.tmp"' EXIT
  curl --fail --location --retry 3 -o "$p.tmp" https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.12.24/sherpa-onnx-1.12.24.aar
  check "$p.tmp"
  mv "$p.tmp" "$p"
fi
