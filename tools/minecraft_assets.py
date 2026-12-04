"""Fetch Minecraft's game assets for a set of versions straight from Mojang.

CI keeps these in one cache shared by every mc/* branch (see warm-minecraft-assets.yml). Both
loaders store assets in the same content-addressed layout, ``indexes/<id>.json`` plus
``objects/<xx>/<hash>``, and versions reuse most objects, so one directory serves them all.

    python3 tools/minecraft_assets.py key 26.3 1.21.1           # cache key for these versions
    python3 tools/minecraft_assets.py download DIR 26.3 1.21.1  # fill DIR with what is missing

Talks only to Mojang's servers, never to Maven Central.
"""

import argparse
import hashlib
import json
import sys
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
OBJECT_URL = "https://resources.download.minecraft.net/{prefix}/{hash}"
ATTEMPTS = 5
WORKERS = 16


def fetch(url: str) -> bytes:
    for attempt in range(1, ATTEMPTS + 1):
        try:
            with urllib.request.urlopen(url, timeout=60) as response:
                return response.read()
        except OSError as error:
            if attempt == ATTEMPTS:
                raise RuntimeError(f"{url}: {error}") from error
            time.sleep(2**attempt)
    raise AssertionError("unreachable")


def asset_indexes(versions: list[str]) -> dict[str, str]:
    """Asset index id -> index URL, for each requested Minecraft version."""
    manifest = json.loads(fetch(MANIFEST_URL))
    urls = {entry["id"]: entry["url"] for entry in manifest["versions"]}
    missing = [version for version in versions if version not in urls]
    if missing:
        sys.exit(f"Not in Mojang's version manifest: {', '.join(missing)}")
    indexes = {}
    for version in versions:
        asset_index = json.loads(fetch(urls[version]))["assetIndex"]
        indexes[asset_index["id"]] = asset_index["url"]
    return indexes


def cache_key(indexes: dict[str, str]) -> str:
    return "minecraft-assets-" + "-".join(sorted(indexes, key=lambda i: (len(i), i)))


def download(directory: Path, indexes: dict[str, str]) -> None:
    objects = {}
    for index_id, url in indexes.items():
        data = fetch(url)
        path = directory / "indexes" / f"{index_id}.json"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        for entry in json.loads(data)["objects"].values():
            objects[entry["hash"]] = entry["size"]

    def target(digest: str) -> Path:
        return directory / "objects" / digest[:2] / digest

    missing = [d for d, size in objects.items() if not target(d).is_file() or target(d).stat().st_size != size]
    print(f"{len(objects)} objects across {len(indexes)} indexes, {len(missing)} to download")

    def fetch_object(digest: str) -> None:
        data = fetch(OBJECT_URL.format(prefix=digest[:2], hash=digest))
        if hashlib.sha1(data).hexdigest() != digest:
            raise RuntimeError(f"object {digest} failed its hash check")
        path = target(digest)
        path.parent.mkdir(parents=True, exist_ok=True)
        partial = path.with_suffix(".part")
        partial.write_bytes(data)
        partial.replace(path)

    with ThreadPoolExecutor(WORKERS) as pool:
        list(pool.map(fetch_object, missing))


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("key").add_argument("versions", nargs="+")
    fill = commands.add_parser("download")
    fill.add_argument("directory", type=Path)
    fill.add_argument("versions", nargs="+")
    args = parser.parse_args()

    indexes = asset_indexes(sorted(set(args.versions)))
    if args.command == "key":
        print(cache_key(indexes))
    else:
        download(args.directory, indexes)


if __name__ == "__main__":
    main()
