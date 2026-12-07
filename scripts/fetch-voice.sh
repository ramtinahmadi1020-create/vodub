#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
asset=app/build/generated/voice-assets/ganji-persian.tar.bz2
hash=6eae2acccd1b4460159fa5acdad4bb5d2df6d64d8da3e4029dbdff4db14e7a7a
mkdir -p "$(dirname "$asset")"
check() { printf '%s  %s\n' "$hash" "$1" | sha256sum -c -; }
if ! check "$asset" 2>/dev/null; then
  trap 'rm -f "$asset.tmp"' EXIT
  curl --fail --location --retry 3 -o "$asset.tmp" 'https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-fa_IR-ganji-medium.tar.bz2'
  check "$asset.tmp"
  mv "$asset.tmp" "$asset"
fi
python3 - "$asset" <<'PY'
import sys, tarfile
from pathlib import PurePosixPath
with tarfile.open(sys.argv[1], 'r:bz2') as archive:
    files = set()
    total = 0
    for entry in archive:
        path = PurePosixPath(entry.name)
        if path.is_absolute() or '..' in path.parts or not (entry.isfile() or entry.isdir()):
            raise SystemExit(f'Unsafe model entry: {entry.name}')
        if entry.isfile():
            files.add(path)
            total += entry.size
    models = [path for path in files if path.suffix == '.onnx']
    if len(models) != 1 or total > 1_000_000_000:
        raise SystemExit('Unexpected model layout or extracted size')
    root = models[0].parent
    if not {root / 'tokens.txt', root / 'espeak-ng-data' / 'phontab'} <= files:
        raise SystemExit('Missing tokenizer or phoneme files')
PY
