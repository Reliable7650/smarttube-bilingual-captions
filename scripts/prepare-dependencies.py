#!/usr/bin/env python3
"""Fetch the pinned speech runtime and, optionally, the English model."""

import argparse
import hashlib
import json
from pathlib import Path
import shutil
import struct
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SHERPA_URL = (
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/"
    "sherpa-onnx-static-link-onnxruntime-2.0.4.aar"
)
SHERPA_SHA256 = "0a8a733aeec4da28f0a22375606ee1c7d8b9c7125babd707a9a0d4e3a3975087"
MODEL_URL = (
    "https://huggingface.co/Banafo/Kroko-ASR/resolve/"
    "d45212aeb212dd66083dd22710c9954f40ff8cc1/Kroko-EN-Community-64-L-Streaming-001.data"
)
MODEL_SHA256 = "59a1e64cfbe33d35096f69056c484f02778a5d2c0c95016d3e2948588fc72e9c"


def download(url, file, expected):
    print(f"Downloading {file.name}", flush=True)
    subprocess.run(["curl", "--fail", "--location", "--silent", "--show-error",
                    "--retry", "3", "--output", str(file), url], check=True)
    digest = hashlib.sha256()
    with file.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    if digest.hexdigest() != expected:
        raise SystemExit(f"SHA-256 mismatch for {file.name}")


def read_block(stream):
    size, = struct.unpack("<I", stream.read(4))
    block = stream.read(size)
    if len(block) != size:
        raise SystemExit("Incomplete Kroko model block")
    return block


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--aar-only", action="store_true", help="Prepare dependencies for JVM tests")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as directory:
        scratch = Path(directory)
        aar = scratch / "sherpa-onnx-2.0.4.aar"
        download(SHERPA_URL, aar, SHERPA_SHA256)
        libraries = ROOT / "app/libs"
        libraries.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(aar, libraries / aar.name)
        if args.aar_only:
            return
        archive = scratch / "kroko.data"
        download(MODEL_URL, archive, MODEL_SHA256)
        audio_assets = ROOT / "app/src/main/assets/asr"
        audio_assets.mkdir(parents=True, exist_ok=True)
        with archive.open("rb") as stream:
            if json.loads(read_block(stream)).get("free") is not True:
                raise SystemExit("Expected the Kroko Community model")
            for name in ("encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"):
                (audio_assets / name).write_bytes(read_block(stream))
            if stream.read(1):
                raise SystemExit("Unexpected extra data in the Kroko model")
        print("The Android TV build dependencies are ready.")


if __name__ == "__main__":
    main()
