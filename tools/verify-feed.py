#!/usr/bin/env python3
"""Validate the first public provider feed against its local assets."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import zipfile

root = Path(__file__).resolve().parents[1]
raw = "https://raw.githubusercontent.com/snk-016/3arabi-desktop/main/"
releases = "https://github.com/snk-016/3arabi-desktop/releases/download/"
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--release", action="store_true", help="require at least one approved provider")
args = parser.parse_args()

def require(condition, message):
    if not condition:
        raise SystemExit(message)

def load(relative):
    return json.loads((root / relative).read_text(encoding="utf-8"))

repo = load("repo.json")
plugins = load("plugins.json")
approved = load("catalog/release-allowlist.json")["providers"]
require(repo["manifestVersion"] == 1 and repo["pluginLists"] == [raw + "plugins.json"], "Invalid repository manifest")
require(isinstance(plugins, list), "Invalid provider catalog")
require(plugins or not args.release, "No providers have redistribution clearance")
ids = set()
classes = set()
assets = set()
checksums = {}
for row in plugins:
    identity = row["internalName"]
    require(re.fullmatch(r"3arabi-desktop-[a-z0-9]+(?:-[a-z0-9]+)*", identity) and identity not in ids, "Invalid or duplicate public identity")
    require(row["version"] == 1, f"{identity}: first public version must be 1")
    filename = f"{identity}-v1.jar"
    require(row["url"] == releases + "providers-v1/" + filename, f"{identity}: invalid GitHub asset URL")
    asset = root / "packages" / filename
    with asset.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    require(row["fileHash"] == "sha256-" + digest and row["fileSize"] == asset.stat().st_size,
            f"{identity}: asset is inconsistent with catalog")
    with zipfile.ZipFile(asset) as jar:
        manifest = json.loads(jar.read("manifest.json"))
        entry = manifest["pluginClassName"]
        require(manifest["version"] == 1 and entry.startswith("io.github.snk016.arabidesktop.")
                and entry not in classes and entry.replace(".", "/") + ".class" in jar.namelist()
                and not any(name.lower().endswith(".dex") for name in jar.namelist()), f"{identity}: invalid JVM manifest")
    ids.add(identity)
    classes.add(entry)
    assets.add(filename)
    checksums[f"packages/{filename}"] = digest
require(len(approved) == len(ids) and set(approved) == ids, "Catalog differs from the release allowlist")
require({p.name for p in (root / "packages").glob("*")} == assets, "Unexpected package assets")
for relative in ("repo.json", "plugins.json"):
    checksums[relative] = hashlib.sha256((root / relative).read_bytes()).hexdigest()
recorded = dict((path, digest) for digest, path in (line.split("  ", 1) for line in
                (root / "SHA256SUMS").read_text(encoding="utf-8").splitlines()))
require(recorded == checksums, "SHA-256 manifest mismatch")
print(f"Verified feed and checksums for {len(ids)} approved providers")
