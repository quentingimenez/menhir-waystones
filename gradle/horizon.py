"""Downloads Horizon and prepares it: horizon.py <version> <sha256> <folder>. Linux only.

It needs the official files of the game, which are downloaded from Mojang: client, server, libraries, assets.
"""
import hashlib
import io
import json
import shutil
import subprocess
import sys
import tarfile
import tempfile
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

RELEASE = "https://github.com/horizon-rust/horizon/releases/download/{}/horizon-linux-x86_64.tar.gz"
VERSION = "https://piston-meta.mojang.com/v1/packages/{}/{}.json"
ASSETS = "https://resources.download.minecraft.net"
OTHER_SYSTEMS = ("macos", "windows", "osx", "aarch_64", "arm64")


def download(url, digest, algorithm="sha1"):
    for _ in range(4):
        try:
            data = urllib.request.urlopen(url, timeout=120).read()
        except OSError:
            continue
        if hashlib.new(algorithm, data).hexdigest() == digest:
            return data
    raise SystemExit(f"Cannot download {url}, or it is not the expected file")


def save(url, path, sha1):
    data = download(url, sha1)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


def is_for_linux(library):
    rules = library.get("rules", [])
    allowed = not rules or any(
        rule["action"] == "allow" and rule.get("os", {}).get("name", "linux") == "linux" for rule in rules)
    return allowed and not any(system in library["name"] for system in OTHER_SYSTEMS)


def fetch_game(lock, root):
    # The very file Horizon was made with: Mojang publishes others for the same version, which it refuses
    sha1 = lock["manifest_sha1"]
    save(VERSION.format(sha1, lock["version"]), root / "version.json", sha1)
    info = json.loads((root / "version.json").read_text())
    index = info["assetIndex"]
    index_file = root / "assets/indexes" / f"{index['id']}.json"
    save(index["url"], index_file, index["sha1"])
    jobs = [(info["downloads"][side]["url"], root / f"{side}.jar", info["downloads"][side]["sha1"])
            for side in ("client", "server")]
    for library in filter(is_for_linux, info["libraries"]):
        artifact = library["downloads"]["artifact"]
        jobs.append((artifact["url"], root / "libraries" / artifact["path"], artifact["sha1"]))
    for name, asset in json.loads(index_file.read_text())["objects"].items():
        if not name.endswith(".ogg"):
            path = f"{asset['hash'][:2]}/{asset['hash']}"
            jobs.append((f"{ASSETS}/{path}", root / "assets/objects" / path, asset["hash"]))
    with ThreadPoolExecutor(16) as pool:
        list(pool.map(lambda job: save(*job), jobs))


def main(version, sha256, folder):
    folder.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=folder.parent) as temporary:
        work = Path(temporary)
        with tarfile.open(fileobj=io.BytesIO(download(RELEASE.format(version), sha256, "sha256"))) as archive:
            archive.extractall(work / "release", filter="data")
        release = next((work / "release").iterdir())
        game = work / "game"
        fetch_game(json.loads((release / "research-lock.json").read_text())["minecraft"], game)
        subprocess.run([release / "horizon-prepare", "--prepare", "--server-jar", game / "server.jar",
                        "--version-json", game / "version.json", "--client-jar", game / "client.jar",
                        "--libraries-dir", game / "libraries", "--assets-dir", game / "assets",
                        "--output", release / "resources"], cwd=release, check=True)
        shutil.rmtree(release / ".local", ignore_errors=True)
        try:
            release.rename(folder)
        except OSError:
            # Another copy of the project was faster
            if not folder.exists():
                raise


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], Path(sys.argv[3]))
