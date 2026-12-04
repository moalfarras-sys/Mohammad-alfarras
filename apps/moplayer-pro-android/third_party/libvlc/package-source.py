#!/usr/bin/env python3
"""Export pinned, complete corresponding source from the audited native build."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tarfile

recipe = Path(__file__).resolve().parent
source, destination = map(Path, sys.argv[1:])
if destination.exists():
    raise SystemExit("Refusing to overwrite an existing source bundle")
provenance = json.loads((recipe / "sources.json").read_text())
assert subprocess.check_output(["git", "-C", str(source), "rev-parse", "HEAD"], text=True).strip() == provenance["jniCommit"]
assert subprocess.check_output(["git", "-C", str(source / "vlc"), "rev-parse", "HEAD^{tree}"], text=True).strip() == provenance["patchedVlcTree"]
destination.mkdir(parents=True)
(destination / "source").mkdir()
for repository, prefix, name in ((source, "libvlcjni/", "libvlcjni"), (source / "vlc", "vlc/", "vlc-patched")):
    subprocess.run(["git", "-C", str(repository), "archive", "--format=tar.gz", f"--prefix={prefix}",
                    f"--output={destination / 'source' / (name + '.tar.gz')}", "HEAD"], check=True)
# Preserve only source object databases and revision refs, without user configuration,
# remotes, hooks, reflogs, credentials or build products.
with tarfile.open(destination / "source/git-metadata.tar.gz", "w:gz") as archive:
    for repository, prefix in ((source, "libvlcjni/.git"), (source / "vlc", "libvlcjni/vlc/.git")):
        for part in ("HEAD", "shallow", "packed-refs", "refs", "objects"):
            path = repository / ".git" / part
            if path.exists():
                archive.add(path, arcname=f"{prefix}/{part}")
contrib = destination / "contrib"
contrib.mkdir()
for entry in provenance["contribSources"]:
    path = source / "vlc/contrib/tarballs" / entry["file"]
    assert path.stat().st_size == entry["bytes"]
    assert hashlib.sha256(path.read_bytes()).hexdigest() == entry["sha256"], path.name
    shutil.copyfile(path, contrib / path.name)
tools = destination / "tools"
tools.mkdir()
for path in (source / "vlc/extras/tools").iterdir():
    if path.is_file() and path.name.endswith((".tar.gz", ".tar.bz2", ".tar.xz")):
        shutil.copyfile(path, tools / path.name)
shutil.copytree(recipe, destination / "recipe", ignore=shutil.ignore_patterns("__pycache__", "*.pyc"))
shutil.copyfile(recipe / "README.md", destination / "README.md")
evidence = destination / "build-config"
for path in (source / "vlc").glob("build-android-*/config.h"):
    target = evidence / path.parent.name
    target.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(path, target / path.name)
for path in (source / "vlc/contrib").glob("contrib-android-*/config.mak"):
    target = evidence / path.parent.name
    target.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(path, target / path.name)
    for name in ("config.h", "config_components.h"):
        config = path.parent / "ffmpeg" / name
        if config.is_file():
            shutil.copyfile(config, target / ("ffmpeg-" + name))
with (destination / "SHA256SUMS").open("w") as output:
    for path in sorted(destination.rglob("*")):
        if path.is_file() and path.name != "SHA256SUMS":
            output.write(f"{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.relative_to(destination).as_posix()}\n")
print(destination)
