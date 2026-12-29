"""What horizon.py accepts as a build of Horizon: ./gradlew testHorizonScript"""
import base64
import hashlib
import io
import json
import os
import random
import tarfile
import tempfile
import time
import unittest
from pathlib import Path
from unittest import mock

import horizon

# Published by Horizon with its build a397cae of 2026-12-28
SUMS = b"".join(line + b"\n" for line in (
    b"146cfccdf705c3d9e44ac57634900f94f570a2504811c11e98c233c864848cd2  horizon-linux-x86_64.tar.gz",
    b"7f2a87ff7325e0e13680756d8fd93fc0da670a6317a799b25c3edc36b9e9f9de  horizon-windows-x64.zip",
    b"aa071eb3dee50887f365b4a253c3f528f9cdb228d6dd97be51c6dfabdda24c0c  horizon-windows-arm64.zip",
    b"ffd0e06904423f0d4ee9a8c99d11f80974930af6e26b36be76311e9aee7d100c  horizon-linux-musl-x86_64.tar.gz",
    b"5d1ff2299911a4297689cad5cea3e6985f07ddc2004b3836b353e87c968b5b2d  horizon-macos-arm64.zip",
    b"77aec91031389a33ba3dbaa751316a4e2735294ff17469eb5a2873a04c9e8b13  horizon-macos-x64.zip",
    b"1cb5e02b6691981047084e921dccdafbdc6cce53064af2b29bea2ac4862482e8  horizon-server-linux-x86_64.tar.gz",
    b"1868caa93c77249468bf50eb7dc9a79969764f7e1b1cc072481517d98a143c18  horizon-source.tar.gz",
    b"483b86b2e50a87041291656a02ea7589647c607cab70c7126a00dce5afe20416  sdk.json",
))
SIGNATURES = b"/ZWObQdui2cSt3/LRzpvjcszzNK3T32rcJ9GFe+3qax5oqOpj87+Hb7kico0tgC8vxJZhklcgkt4vsYLmUFiDg==\n"
# Signed by Horizon too, but for the same build under another name
OTHER_SIGNATURES = b"L9LJ9U+G5on1l8jddm4MGGp3RC5obpfXNT01+RkfwjS6MBE7hzu9S/X9rh1BwbXCe0jPaNc8SgneCJzXJSm9AA==\n"
DAY = 86400


class DownloadTest(unittest.TestCase):
    FILE = b"a build of Horizon"

    def download(self, answers, *expected):
        """Asks a site which gives these answers in turn, an error being a failure of the network."""
        with mock.patch.object(horizon.urllib.request, "urlopen", side_effect=answers) as site:
            try:
                return horizon.download("https://horizon.invalid/file", *expected)
            finally:
                self.asked = site.call_count

    def test_gives_the_file_with_the_expected_checksum(self):
        self.assertEqual(self.FILE, self.download([io.BytesIO(self.FILE)], hashlib.sha1(self.FILE).hexdigest()))
        self.assertEqual(1, self.asked)

    def test_checks_with_the_algorithm_it_is_given(self):
        sha256 = hashlib.sha256(self.FILE).hexdigest()
        self.assertEqual(self.FILE, self.download([io.BytesIO(self.FILE)], sha256, "sha256"))

    def test_gives_a_file_whose_checksum_nobody_knows_yet(self):
        self.assertEqual(self.FILE, self.download([io.BytesIO(self.FILE)]))

    def test_refuses_a_file_with_another_checksum(self):
        with self.assertRaises(SystemExit):
            self.download([io.BytesIO(b"another file") for _ in range(9)], hashlib.sha1(self.FILE).hexdigest())
        self.assertEqual(4, self.asked)

    def test_asks_again_after_a_failure_or_half_a_file(self):
        answers = [OSError("no network"), io.BytesIO(self.FILE[:5]), io.BytesIO(self.FILE)]
        self.assertEqual(self.FILE, self.download(answers, hashlib.sha1(self.FILE).hexdigest()))
        self.assertEqual(3, self.asked)


class SignatureTest(unittest.TestCase):
    def test_accepts_what_horizon_signed(self):
        horizon.check_signature(SUMS, SIGNATURES)

    def test_accepts_one_good_signature_among_others(self):
        horizon.check_signature(SUMS, OTHER_SIGNATURES + SIGNATURES)

    def test_refuses_another_archive(self):
        with self.assertRaises(SystemExit):
            horizon.check_signature(SUMS.replace(b"146c", b"246c"), SIGNATURES)

    def test_refuses_a_signature_of_something_else(self):
        with self.assertRaises(SystemExit):
            horizon.check_signature(SUMS, OTHER_SIGNATURES)

    def test_refuses_what_nobody_signed(self):
        with self.assertRaises(SystemExit):
            horizon.check_signature(SUMS, b"")

    def test_refuses_what_is_not_a_signature(self):
        with self.assertRaises(SystemExit):
            horizon.check_signature(SUMS, b"signed, trust me\n")

    def test_refuses_any_bit_changed_in_the_checksums_or_in_the_signature(self):
        signature = base64.b64decode(SIGNATURES)
        chance = random.Random(2026)
        for _ in range(40):
            for content in (SUMS, signature):
                changed = bytearray(content)
                changed[chance.randrange(len(changed))] ^= 1 << chance.randrange(8)
                sums, signatures = (changed, SIGNATURES) if content is SUMS else (SUMS, base64.b64encode(changed))
                with self.assertRaises(SystemExit, msg=bytes(changed)):
                    horizon.check_signature(bytes(sums), signatures)

    def test_refuses_any_noise_as_a_signature(self):
        chance = random.Random(2026)
        for _ in range(40):
            for noise in (chance.randbytes(chance.randrange(200)), base64.b64encode(chance.randbytes(64))):
                with self.assertRaises(SystemExit, msg=noise):
                    horizon.check_signature(SUMS, noise)


class ChecksumTest(unittest.TestCase):
    def test_reads_the_one_of_the_linux_archive(self):
        self.assertEqual("146cfccdf705c3d9e44ac57634900f94f570a2504811c11e98c233c864848cd2", horizon.checksum(SUMS))

    def test_refuses_a_release_without_the_archive(self):
        with self.assertRaises(SystemExit):
            horizon.checksum(SUMS.replace(b"horizon-linux-x86_64", b"horizon-linux-arm64"))


class OldBuildsTest(unittest.TestCase):
    def test_forgets_only_the_builds_nobody_played_for_days(self):
        with tempfile.TemporaryDirectory() as temporary:
            cache = Path(temporary)
            ages = {"played": 30, "old": horizon.DAYS_KEPT + 1, "recent": horizon.DAYS_KEPT - 1}
            for name, days in ages.items():
                (cache / name / "resources").mkdir(parents=True)
                moment = time.time() - days * DAY
                os.utime(cache / name, (moment, moment))
            horizon.forget_old_builds(cache, cache / "played")
            self.assertEqual(["played", "recent"], sorted(build.name for build in cache.iterdir()))


class InstallTest(unittest.TestCase):
    LOCK = {"minecraft": {"version": "26.4", "manifest_sha1": "0123"}}

    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.builds = Path(temporary.name)
        self.folder = self.builds / "newest"
        self.archive = self.pack({"research-lock.json": json.dumps(self.LOCK).encode(),
                                  # The real one makes the resources: this one only tells that it ran
                                  "horizon-prepare": b'#!/bin/sh\necho "$@" > prepared.txt\n'})

    @staticmethod
    def pack(files):
        packed = io.BytesIO()
        with tarfile.open(fileobj=packed, mode="w:gz") as archive:
            for name, content in files.items():
                file = tarfile.TarInfo("horizon/" + name)
                file.size = len(content)
                file.mode = 0o755
                archive.addfile(file, io.BytesIO(content))
        return packed.getvalue()

    def install(self, sha256, fetch_game=None):
        """Installs the archive which the site of Horizon gives, if it is the one with this checksum."""
        with mock.patch.object(horizon.urllib.request, "urlopen", lambda url, timeout: io.BytesIO(self.archive)), \
                mock.patch.object(horizon, "fetch_game", side_effect=fetch_game) as game:
            try:
                horizon.install(sha256, self.folder)
            finally:
                self.games = [call.args for call in game.call_args_list]

    def test_installs_the_archive_and_the_game_it_was_made_with(self):
        self.install(hashlib.sha256(self.archive).hexdigest())
        self.assertEqual([self.folder], list(self.builds.iterdir()))
        self.assertIn("--prepare", (self.folder / "prepared.txt").read_text())
        self.assertEqual(1, len(self.games))
        self.assertEqual(self.LOCK["minecraft"], self.games[0][0])

    def test_installs_nothing_from_another_archive(self):
        with self.assertRaises(SystemExit):
            self.install(hashlib.sha256(b"the archive which Horizon signed").hexdigest())
        self.assertEqual([], list(self.builds.iterdir()))
        self.assertEqual([], self.games)

    def test_leaves_the_build_which_another_copy_of_the_project_installed_meanwhile(self):
        def install_first(lock, root):
            (self.folder / "resources").mkdir(parents=True)

        self.install(hashlib.sha256(self.archive).hexdigest(), install_first)
        self.assertEqual([self.folder], list(self.builds.iterdir()))
        self.assertEqual(["resources"], [file.name for file in self.folder.iterdir()])


class NewestBuildTest(unittest.TestCase):
    ARCHIVE_SHA256 = "146cfccdf705c3d9e44ac57634900f94f570a2504811c11e98c233c864848cd2"

    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.builds = Path(temporary.name, "builds")
        self.path = Path(temporary.name, "project", "horizon.txt")

    def prepare(self, sums):
        """Runs the script on a release with these checksums, and gives what it installed."""
        published = {"SHA256SUMS": sums, "SHA256SUMS.sig": SIGNATURES}
        with mock.patch.object(horizon, "download", lambda url: published[url.rsplit("/", 1)[1]]), \
                mock.patch.object(horizon, "install", side_effect=lambda sha256, folder: folder.mkdir()) as install:
            try:
                horizon.main(self.builds, self.path)
            finally:
                self.installed = [call.args for call in install.call_args_list]

    def test_installs_the_build_in_a_folder_named_after_its_archive(self):
        self.prepare(SUMS)
        folder = self.builds / self.ARCHIVE_SHA256
        self.assertEqual([(self.ARCHIVE_SHA256, folder)], self.installed)
        self.assertEqual(str(folder), self.path.read_text())

    def test_installs_nothing_which_horizon_did_not_sign(self):
        with self.assertRaises(SystemExit):
            self.prepare(SUMS.replace(b"146c", b"246c"))
        self.assertEqual([], self.installed)
        self.assertFalse(self.path.exists())

    def test_forgets_the_builds_which_nobody_plays_any_more(self):
        old = self.builds / "the build of last month"
        old.mkdir(parents=True)
        long_ago = time.time() - 30 * DAY
        os.utime(old, (long_ago, long_ago))
        self.prepare(SUMS)
        self.assertEqual([self.ARCHIVE_SHA256], [build.name for build in self.builds.iterdir()])

    def test_plays_again_a_build_already_there(self):
        folder = self.builds / self.ARCHIVE_SHA256
        folder.mkdir(parents=True)
        long_ago = time.time() - 30 * DAY
        os.utime(folder, (long_ago, long_ago))
        self.prepare(SUMS)
        self.assertEqual([], self.installed)
        self.assertEqual(str(folder), self.path.read_text())
        # The other copies of the project see that it was played today
        self.assertGreater(folder.stat().st_mtime, time.time() - DAY)


if __name__ == "__main__":
    unittest.main()
