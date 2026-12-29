"""Downloads the newest Horizon and prepares it: horizon.py <folder of the builds> <file for its path>. Linux only.

The launcher gives each new build to the players, so the tests play the newest one too, as long as Horizon signed it.
It needs the official files of the game, which are downloaded from Mojang: client, server, libraries, assets.
"""
import base64
import hashlib
import io
import json
import os
import shutil
import subprocess
import sys
import tarfile
import tempfile
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

# The only release which stays: its files change with each build, and the dated ones are deleted after a week
RELEASE = "https://github.com/horizon-rust/horizon/releases/download/nightly/{}"
ARCHIVE = "horizon-linux-x86_64.tar.gz"
# Horizon signs this line, then the checksums of its files
SIGNED = b"horizon release nightly\n"
# The ones its launcher trusts: crates/horizon-release-sign/release-keys.txt
KEYS = ("MU4oiIQcCxkZvbwSjjXs7SySCuM6ywRQ3nGaJYZG0gw=", "m++JJAsVOqwwVfOArWR4yvwctB7mxJbeapvFs2ZcUfw=")
# What openssl reads before the 32 bytes of such a key
KEY_START = bytes.fromhex("302a300506032b6570032100")
# A build takes 650 MB, and a new one comes out almost every day
DAYS_KEPT = 2
VERSION = "https://piston-meta.mojang.com/v1/packages/{}/{}.json"
ASSETS = "https://resources.download.minecraft.net"
OTHER_SYSTEMS = ("macos", "windows", "osx", "aarch_64", "arm64")


def download(url, digest=None, algorithm="sha1"):
    for _ in range(4):
        try:
            data = urllib.request.urlopen(url, timeout=120).read()
        except OSError:
            continue
        if digest is None or hashlib.new(algorithm, data).hexdigest() == digest:
            return data
    raise SystemExit(f"Cannot download {url}, or it is not the expected file")


def save(url, path, sha1):
    data = download(url, sha1)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


def is_signed(message, signature, key):
    try:
        contents = (KEY_START + base64.b64decode(key), message, base64.b64decode(signature))
    except ValueError:
        # Not even a signature
        return False
    with tempfile.TemporaryDirectory() as temporary:
        files = [Path(temporary, name) for name in ("key", "message", "signature")]
        for file, content in zip(files, contents):
            file.write_bytes(content)
        return subprocess.run(["openssl", "pkeyutl", "-verify", "-pubin", "-keyform", "DER", "-inkey", files[0],
                               "-rawin", "-in", files[1], "-sigfile", files[2]], capture_output=True).returncode == 0


def check_signature(sums, signatures):
    """Refuses checksums which Horizon did not sign: nothing else tells that a build comes from it."""
    message = SIGNED + sums
    if not any(is_signed(message, signature, key) for signature in signatures.split() for key in KEYS):
        raise SystemExit("The newest Horizon is not signed with a key of Horizon")


def checksum(sums):
    for line in sums.decode().splitlines():
        digest, name = line.split()
        if name == ARCHIVE:
            return digest
    raise SystemExit(f"No {ARCHIVE} in the newest Horizon")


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


def install(sha256, folder):
    with tempfile.TemporaryDirectory(dir=folder.parent) as temporary:
        work = Path(temporary)
        with tarfile.open(fileobj=io.BytesIO(download(RELEASE.format(ARCHIVE), sha256, "sha256"))) as archive:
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


def forget_old_builds(builds, played):
    limit = time.time() - DAYS_KEPT * 86400
    for build in builds.iterdir():
        if build != played and build.stat().st_mtime < limit:
            shutil.rmtree(build, ignore_errors=True)


def main(builds, path):
    builds.mkdir(parents=True, exist_ok=True)
    sums = download(RELEASE.format("SHA256SUMS"))
    check_signature(sums, download(RELEASE.format("SHA256SUMS.sig")))
    # Named after its archive: another build never takes the place of this one
    folder = builds / checksum(sums)
    if not folder.exists():
        install(folder.name, folder)
    # Played today: the other copies of the project keep it
    os.utime(folder)
    forget_old_builds(builds, folder)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(str(folder))


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]))
