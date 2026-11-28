#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p app/src/main/assets
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
curl --fail --location --retry 3 --connect-timeout 20 --max-time 180 'https://storage.googleapis.com/download.tensorflow.org/models/tflite/coco_ssd_mobilenet_v1_1.0_quant_2018_06_29.zip' -o "$work/model.zip"
unzip -p "$work/model.zip" detect.tflite > "$work/detect.tflite"
python3 - "$work/detect.tflite" <<'PY'
import pathlib,sys
p=pathlib.Path(sys.argv[1]); b=p.read_bytes(); assert len(b)>100000 and b[4:8]==b'TFL3', 'Invalid TFLite file'
PY
cp "$work/detect.tflite" app/src/main/assets/detect.tflite
sha256sum app/src/main/assets/detect.tflite
