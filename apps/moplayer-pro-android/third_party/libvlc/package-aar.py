#!/usr/bin/env python3
"""Package all four rebuilt native ABIs with the unchanged 3.7.6 Java wrapper."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile

recipe = Path(__file__).resolve().parent
source, output, strip = map(Path, sys.argv[1:])
abis = ("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
with tempfile.TemporaryDirectory(prefix="moplayer-libvlc-aar-") as temporary:
    stage = Path(temporary)
    shutil.copytree(recipe / "wrapper", stage, dirs_exist_ok=True)
    notices = stage / "assets/moplayer-libvlc-licenses"
    shutil.copytree(recipe / "licenses", notices)
    provenance = json.loads((recipe / "sources.json").read_text())
    provenance["native"] = []
    for abi in abis:
        native = source / "libvlc/jni/libs" / abi
        for name in ("libc++_shared.so", "libvlcjni.so", "libvlc.so"):
            destination = stage / "jni" / abi / name
            destination.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(native / name, destination)
            subprocess.run([str(strip), "--strip-unneeded", str(destination)], check=True)
            provenance["native"].append({"file": destination.relative_to(stage).as_posix(),
                "bytes": destination.stat().st_size, "sha256": hashlib.sha256(destination.read_bytes()).hexdigest()})
    (notices / "sources.json").write_text(json.dumps(provenance, indent=2) + "\n")
    output.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path in sorted(stage.rglob("*")):
            if path.is_file():
                entry = zipfile.ZipInfo(path.relative_to(stage).as_posix(), (2026, 11, 12, 0, 0, 0))
                entry.compress_type = zipfile.ZIP_DEFLATED
                entry.external_attr = 0o100644 << 16
                archive.writestr(entry, path.read_bytes(), compresslevel=9)
print(json.dumps({"file": str(output), "bytes": output.stat().st_size,
                  "sha256": hashlib.sha256(output.read_bytes()).hexdigest()}))
