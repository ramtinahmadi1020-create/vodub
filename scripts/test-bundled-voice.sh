#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
python3 -m venv "$work/venv"
"$work/venv/bin/pip" -q install sherpa-onnx==1.12.26
unzip -p app/build/outputs/apk/debug/app-debug.apk assets/ganji-persian.tar.bz2 > "$work/voice.tar.bz2"
mkdir "$work/voice"
tar -xjf "$work/voice.tar.bz2" -C "$work/voice"
"$work/venv/bin/python" - "$work/voice" <<'PY'
import math, sys
from pathlib import Path
import sherpa_onnx as sherpa
model, = Path(sys.argv[1]).rglob('*.onnx')
root = model.parent
vits = sherpa.OfflineTtsVitsModelConfig(model=str(model), tokens=str(root/'tokens.txt'), data_dir=str(root/'espeak-ng-data'))
config = sherpa.OfflineTtsConfig(model=sherpa.OfflineTtsModelConfig(vits=vits, num_threads=2), silence_scale=0.7)
assert config.validate(), 'Persian voice configuration did not validate'
tts = sherpa.OfflineTts(config)
for line in ('سلام! حالت چطوره؟', 'این یک نمونه از صدای فارسی است.'):
    audio = tts.generate(line, sid=0, speed=1.4)
    assert audio.sample_rate > 0 and len(audio.samples) > audio.sample_rate // 4
    peak = max(map(abs, audio.samples))
    assert math.isfinite(peak) and peak > 0.001, 'Bundled voice produced silent or invalid audio'
    print(f'Bundled Persian voice produced {len(audio.samples)} samples at {audio.sample_rate} Hz, peak {peak:.3f}')
PY
