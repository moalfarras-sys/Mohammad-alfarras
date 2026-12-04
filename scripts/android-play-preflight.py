#!/usr/bin/env python3
"""Verify the actual signed Google Play bundle; never read or print signing secrets."""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import struct
import subprocess
import xml.etree.ElementTree as ET
import zipfile

ANDROID = "{http://schemas.android.com/apk/res/android}"
PACKAGES = {"classic": "com.mo.moplayer", "pro": "com.moalfarras.moplayerpro"}
EXPECTED_SIGNER = "97dad77680a62c4ead62634f59b4d4a44315dba6687bde9cb4576a6a527a593d"
FORBIDDEN = {
    "REQUEST_INSTALL_PACKAGES", "MANAGE_EXTERNAL_STORAGE", "QUERY_ALL_PACKAGES",
    "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_MEDIA_AUDIO", "READ_EXTERNAL_STORAGE",
    "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "SYSTEM_ALERT_WINDOW",
}


def command(*args):
    result = subprocess.run(list(map(str, args)), capture_output=True, text=True, timeout=120)
    if result.returncode:
        raise RuntimeError(f"{Path(str(args[0])).name} failed (exit {result.returncode})")
    return result.stdout


def elf_load_alignment(data):
    if not data.startswith(b"\x7fELF") or data[4] != 2:
        raise ValueError("Expected a 64-bit ELF native library")
    order = "<" if data[5] == 1 else ">"
    offset = struct.unpack_from(order + "Q", data, 32)[0]
    entry_size, count = struct.unpack_from(order + "HH", data, 54)
    return [struct.unpack_from(order + "Q", data, offset + index * entry_size + 48)[0]
            for index in range(count)
            if struct.unpack_from(order + "I", data, offset + index * entry_size)[0] == 1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("product", choices=PACKAGES)
    parser.add_argument("bundle", type=Path)
    parser.add_argument("--bundletool", type=Path, required=True)
    parser.add_argument("--java", default="java")
    parser.add_argument("--keytool", default="keytool")
    parser.add_argument("--jarsigner", default="jarsigner")
    parser.add_argument("--report", type=Path, required=True)
    args = parser.parse_args()
    bundle = args.bundle.resolve(strict=True)
    tool = args.bundletool.resolve(strict=True)
    command(args.java, "-jar", tool, "validate", f"--bundle={bundle}")
    manifest = ET.fromstring(command(args.java, "-jar", tool, "dump", "manifest", f"--bundle={bundle}"))
    config = command(args.java, "-jar", tool, "dump", "config", f"--bundle={bundle}")
    package = manifest.get("package")
    assert package == PACKAGES[args.product], "Wrong application identity"
    sdk = manifest.find("uses-sdk")
    assert sdk is not None and int(sdk.get(ANDROID + "targetSdkVersion", "0")) >= 36, "Phone submission must target API 36+"
    minimum_sdk = int(sdk.get(ANDROID + "minSdkVersion", "0"))
    if args.product == "pro":
        assert minimum_sdk >= 24, "Paid Pro automatic protection requires API 24+"
    app = manifest.find("application")
    assert app is not None and app.get(ANDROID + "debuggable", "false") == "false", "Debug bundle cannot be submitted"
    assert app.get(ANDROID + "banner"), "TV launcher banner is missing"
    assert app.get(ANDROID + "allowBackup") == "false", "Provider sources must not enter cloud backup"
    permissions = sorted(node.get(ANDROID + "name", "") for node in manifest.findall("uses-permission"))
    forbidden = FORBIDDEN.intersection(name.removeprefix("android.permission.") for name in permissions)
    assert not forbidden, f"Unnecessary or sideload-only permissions: {sorted(forbidden)}"
    features = {node.get(ANDROID + "name"): node.get(ANDROID + "required", "true") for node in manifest.findall("uses-feature")}
    for name in ("android.software.leanback", "android.hardware.touchscreen"):
        assert features.get(name) == "false", f"Phone/TV hardware must be optional: {name}"
    categories = {node.get(ANDROID + "name") for activity in app.findall("activity")
                  for intent in activity.findall("intent-filter")
                  if any(action.get(ANDROID + "name") == "android.intent.action.MAIN" for action in intent.findall("action"))
                  for node in intent.findall("category")}
    assert {"android.intent.category.LAUNCHER", "android.intent.category.LEANBACK_LAUNCHER"} <= categories, "Missing phone/TV launcher"
    for node in app.findall("receiver") + app.findall("provider"):
        name = node.get(ANDROID + "name", "")
        assert "UpdateInstallReceiver" not in name and name != "androidx.core.content.FileProvider", "APK installer component in Play bundle"
    assert "PAGE_ALIGNMENT_16K" in config, "Bundle native packaging is not marked 16KB aligned"
    verified = command(args.jarsigner, "-J-Duser.language=en", "-J-Duser.country=US", "-verify", bundle)
    assert "jar verified" in verified.lower(), "Bundle signature not verified"
    certificate = command(args.keytool, "-J-Duser.language=en", "-J-Duser.country=US", "-printcert", "-jarfile", bundle)
    match = re.search(r"SHA256:\s*([0-9A-Fa-f:]+)", certificate)
    assert match and match.group(1).replace(":", "").lower() == EXPECTED_SIGNER, "Unexpected upload signing certificate"
    native = []
    architectures = set()
    with zipfile.ZipFile(bundle) as archive:
        for name in archive.namelist():
            lowered = name.lower()
            assert not lowered.endswith((".jks", ".keystore", "/keystore.properties", "/service-account.json")), "Sensitive signing/service file in bundle"
            if name.startswith("base/lib/") and name.endswith(".so"):
                abi = name.split("/")[2]
                architectures.add(abi)
                if abi in {"arm64-v8a", "x86_64"}:
                    alignment = elf_load_alignment(archive.read(name))
                    assert alignment and min(alignment) >= 16384, f"Native library is not 16KB aligned: {name}"
                    native.append({"file": name, "loadAlignment": alignment})
            if lowered.endswith((".dex", ".json", ".properties")):
                content = archive.read(name)
                assert not re.search(rb"-----BEGIN (?:RSA |EC )?PRIVATE KEY-----[\r\n]+[A-Za-z0-9+/=\r\n]{80,}", content), "Private key material in bundle"
                for token in re.findall(rb"eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+", content):
                    try:
                        payload = token.split(b".")[1]
                        decoded = json.loads(base64.urlsafe_b64decode(payload + b"=" * (-len(payload) % 4)))
                    except (ValueError, UnicodeError):
                        continue
                    assert decoded.get("role") != "service_role", "Server-only credential in bundle"
    assert {"armeabi-v7a", "arm64-v8a"} <= architectures, "TV needs ARM 32/64-bit coverage"
    report = {
        "binaryChecks": "passed", "product": args.product, "package": package,
        "versionName": manifest.get(ANDROID + "versionName"),
        "versionCode": int(manifest.get(ANDROID + "versionCode", "0")),
        "targetSdk": int(sdk.get(ANDROID + "targetSdkVersion")),
        "minSdk": minimum_sdk,
        "file": bundle.name, "bytes": bundle.stat().st_size,
        "sha256": hashlib.sha256(bundle.read_bytes()).hexdigest(),
        "uploadCertificateSha256": EXPECTED_SIGNER, "abis": sorted(architectures),
        "permissions": permissions, "nativeAlignment": native,
        "foregroundServices": [{"name": n.get(ANDROID + "name"), "type": n.get(ANDROID + "foregroundServiceType")}
                               for n in app.findall("service") if n.get(ANDROID + "foregroundServiceType")],
        "storeSubmission": "Requires Play Console access, account/app declarations and review; not proof of publication.",
    }
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps({k: report[k] for k in ("binaryChecks", "package", "versionName", "versionCode", "targetSdk", "bytes", "sha256", "abis")}, indent=2))


if __name__ == "__main__":
    main()
