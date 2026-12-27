#!/usr/bin/env python3
"""tools/pack/cf_pack.py: the committed lock agrees with mods.json, gradle.properties and our required dependencies, and the pack's
manifest is CurseForge's format (cf-pack). Offline.

    python3 tools/test_cf_pack.py
"""
import contextlib
import copy
import io
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import unittest
import zipfile
from types import SimpleNamespace

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'pack'))
import cf_pack  # noqa: E402

# This machine's own Sable (sable_jar in ~/.gradle/gradle.properties) must not reach the tests: each names its own.
cf_pack.USER_GRADLE = os.path.join(tempfile.gettempdir(), 'test-cf-pack-no-such-gradle.properties')


class TheCommittedFiles(unittest.TestCase):
    def test_the_lock_mods_json_and_gradle_properties_agree(self):
        self.assertEqual([], cf_pack.check(cf_pack.load_mods(), cf_pack.read_lock(), cf_pack.props(), cf_pack.required_deps()))

    def test_every_required_dependency_is_found_in_the_template(self):
        deps = cf_pack.required_deps()
        for mod in ('create', 'aeronautics', 'sable', 'geckolib'):
            self.assertIn(mod, deps)
        self.assertNotIn('neoforge', deps)
        self.assertNotIn('minecraft', deps)


class Check(unittest.TestCase):
    def setUp(self):
        self.mods, self.lock, self.p, self.deps = cf_pack.load_mods(), cf_pack.read_lock(), cf_pack.props(), cf_pack.required_deps()

    def wrong(self):
        return '\n'.join(cf_pack.check(self.mods, self.lock, self.p, self.deps))

    def test_a_required_dependency_missing_from_mods_json(self):
        self.mods = [m for m in self.mods if m['mod'] != 'sable']
        self.assertIn('sable: a required dependency of neoforge.mods.toml with no entry', self.wrong())

    def test_a_required_dependency_in_the_recommended_group(self):
        self.mods = copy.deepcopy(self.mods)
        next(m for m in self.mods if m['mod'] == 'create')['group'] = 'recommended'
        self.assertIn("create: required by neoforge.mods.toml but not in the pack's required group", self.wrong())

    def test_a_version_bump_without_resolve(self):
        self.p = dict(self.p, geckolib_version='9.9.9')
        self.assertIn('geckolib: locked geckolib-neoforge-1.21.1-', self.wrong())
        self.assertIn('asks for geckolib-neoforge-1.21.1-9.9.9.jar', self.wrong())

    def test_a_skipped_mod_still_in_the_lock(self):
        self.mods = copy.deepcopy(self.mods)
        next(m for m in self.mods if m['mod'] == 'jade')['skip'] = 'left out'
        self.assertIn('jade: skipped in mods.json but still in the lock', self.wrong())

    def test_a_bundled_mod_missing_from_the_lock(self):
        self.lock = dict(self.lock, bundled=[])
        self.assertIn("computercraft: not in the lock's bundled files", self.wrong())

    def test_a_bundled_mod_bumped_without_resolve(self):
        self.p = dict(self.p, cctweaked_version='1.999.0')
        self.assertIn('computercraft: locked cc-tweaked-1.21.1-forge-1.120.2.jar, gradle.properties asks for cc-tweaked-1.21.1-forge-1.999.0.jar',
                      self.wrong())

    def test_a_bundled_mod_with_no_source_link(self):
        self.lock = copy.deepcopy(self.lock)
        self.lock['bundled'][0]['source'] = ''
        self.assertIn('computercraft: bundled with no "source" link', self.wrong())

    def test_a_bundled_mod_locked_as_a_curseforge_file(self):
        self.lock = copy.deepcopy(self.lock)
        self.lock['files'].append({'mod': 'computercraft', 'projectID': 282001, 'fileID': 1, 'fileName': 'cc.jar'})
        self.assertIn('computercraft: bundled from Modrinth in mods.json but locked as a CurseForge file', self.wrong())

    def test_a_bundled_lock_entry_mods_json_does_not_bundle(self):
        self.mods = [m for m in self.mods if m['mod'] != 'computercraft']
        self.assertIn('computercraft: bundled in the lock but not a Modrinth entry of mods.json', self.wrong())

    def test_a_mod_missing_from_the_lock(self):
        self.lock = copy.deepcopy(self.lock)
        self.lock['files'] = [e for e in self.lock['files'] if e['mod'] != 'jei']
        self.assertIn('jei: not in the lock', self.wrong())

    def test_a_pinned_file_that_moved(self):
        self.lock = copy.deepcopy(self.lock)
        next(e for e in self.lock['files'] if e['mod'] == 'advanced_computer_technic')['fileID'] = 1
        self.assertIn('advanced_computer_technic: locked file 1, mods.json pins 10082182', self.wrong())

    def test_a_lock_entry_mods_json_no_longer_lists(self):
        self.mods = [m for m in self.mods if m['mod'] != 'jade']
        self.assertIn('jade: in the lock but not in mods.json', self.wrong())


class Manifest(unittest.TestCase):
    def setUp(self):
        self.p, self.lock = cf_pack.props(), cf_pack.read_lock()

    def test_the_loader_and_every_file_required(self):
        m = cf_pack.manifest(self.p, cf_pack.chosen(self.lock, False))
        self.assertEqual('minecraftModpack', m['manifestType'])
        self.assertEqual(1, m['manifestVersion'])
        self.assertEqual([{'id': 'neoforge-' + self.p['neo_version'], 'primary': True}], m['minecraft']['modLoaders'])
        self.assertEqual(self.p['minecraft_version'], m['minecraft']['version'])
        self.assertEqual('overrides', m['overrides'])
        self.assertEqual(len(self.lock['files']), len(m['files']))
        for f in m['files']:
            self.assertEqual({'projectID', 'fileID', 'required'}, set(f))
            self.assertIs(True, f['required'])

    def test_minimal_keeps_only_the_required_group(self):
        files = cf_pack.chosen(self.lock, True)
        self.assertTrue(files)
        self.assertEqual({'required'}, {e['group'] for e in files})
        self.assertLess(len(files), len(cf_pack.chosen(self.lock, False)))

    def test_the_server_leaves_out_client_only_mods(self):
        mods = {e['mod'] for e in cf_pack.chosen(self.lock, False, 'server')}
        self.assertNotIn('sodium', mods)
        self.assertIn('create', mods)


class Bundled(unittest.TestCase):
    def setUp(self):
        self.lock = cf_pack.read_lock()

    def test_cc_only_with_its_flag(self):
        self.assertEqual([], cf_pack.extras(self.lock, False))
        got = cf_pack.extras(self.lock, True)
        self.assertEqual(['computercraft'], [b['mod'] for b in got])
        self.assertTrue(got[0]['url'].startswith('https://cdn.modrinth.com/'))
        self.assertRegex(got[0]['sha1'], '^[0-9a-f]{40}$')

    def test_the_jar_must_match_the_locked_sha1(self):
        with tempfile.TemporaryDirectory() as d:
            good = os.path.join(d, 'good.jar')
            with open(good, 'wb') as f:
                f.write(b'cc')
            entry = {'fileName': 'cc.jar', 'url': 'https://example.invalid/cc.jar', 'sha1': cf_pack.sha1(good)}
            real_tested, real_download = cf_pack.tested_jar, cf_pack.download
            cf_pack.tested_jar = lambda mod, p: None
            try:
                cf_pack.download = lambda url, to: shutil.copy(good, to)
                self.assertEqual(entry['sha1'], cf_pack.sha1(cf_pack.bundled_jar(entry, {}, {}, os.path.join(d, 'cache'))))
                cf_pack.download = lambda url, to: open(to, 'wb').close()
                with self.assertRaises(SystemExit):
                    cf_pack.bundled_jar(dict(entry, fileName='other.jar'), {}, {}, os.path.join(d, 'cache'))
                self.assertFalse(os.path.exists(os.path.join(d, 'cache', 'other.jar')), 'a file with the wrong SHA-1 was kept')
            finally:
                cf_pack.tested_jar, cf_pack.download = real_tested, real_download

    def test_the_tested_jar_is_used_when_it_matches(self):
        with tempfile.TemporaryDirectory() as d:
            jar = os.path.join(d, 'tested.jar')
            with open(jar, 'wb') as f:
                f.write(b'tested')
            real = cf_pack.tested_jar
            cf_pack.tested_jar = lambda mod, p: jar
            try:
                self.assertEqual(jar, cf_pack.bundled_jar({'fileName': 'x.jar', 'url': '', 'sha1': cf_pack.sha1(jar)}, {}, {}, d))
            finally:
                cf_pack.tested_jar = real


class Helpers(unittest.TestCase):
    def test_cdn_url(self):
        self.assertEqual('https://mediafilez.forgecdn.net/files/9362/753/a%20b.jar', cf_pack.cdn_url(9362753, 'a b.jar'))
        self.assertEqual('https://mediafilez.forgecdn.net/files/7430/73/tfmg.jar', cf_pack.cdn_url(7430073, 'tfmg.jar'))

    def test_expand_base_drops_the_build_suffix(self):
        p = {'create_version': '6.0.10+mc1.21.1'}
        self.assertEqual('create-6.0.10.jar', cf_pack.expand('create-{create_version.base}.jar', p))
        self.assertEqual('create-6.0.10+mc1.21.1.jar', cf_pack.expand('create-{create_version}.jar', p))

    def test_expand_a_missing_key_stops(self):
        with self.assertRaises(SystemExit):
            cf_pack.expand('{nope}', {})


class Build(unittest.TestCase):
    def test_the_zip_holds_the_manifest_the_list_and_our_jar(self):
        with tempfile.TemporaryDirectory() as d:
            jar, out = os.path.join(d, 'void_reclaimer-test.jar'), os.path.join(d, 'pack.zip')
            with zipfile.ZipFile(jar, 'w') as z:
                z.writestr('x', 'x')
            with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
                cf_pack.build(SimpleNamespace(jar=jar, out=out, minimal=True, with_cc=False))
            with zipfile.ZipFile(out) as z:
                self.assertEqual(['manifest.json', 'modlist.html', 'overrides/mods/void_reclaimer-test.jar'], sorted(z.namelist()))
                m = json.loads(z.read('manifest.json'))
                self.assertEqual(len(cf_pack.chosen(cf_pack.read_lock(), True)), len(m['files']))
                self.assertIn('Void Reclaimer (void_reclaimer-test.jar, inside the pack)', z.read('modlist.html').decode())

    def test_with_cc_carries_its_jar_and_links_its_source(self):
        with tempfile.TemporaryDirectory() as d:
            jar, cc, out = os.path.join(d, 'void_reclaimer-test.jar'), os.path.join(d, 'cc.jar'), os.path.join(d, 'pack.zip')
            for path in (jar, cc):
                with zipfile.ZipFile(path, 'w') as z:
                    z.writestr('x', 'x')
            real = cf_pack.bundled_jar
            cf_pack.bundled_jar = lambda entry, mod, p, cache=None: cc
            try:
                with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
                    cf_pack.build(SimpleNamespace(jar=jar, out=out, minimal=False, with_cc=True))
            finally:
                cf_pack.bundled_jar = real
            name = cf_pack.read_lock()['bundled'][0]['fileName']
            with zipfile.ZipFile(out) as z:
                self.assertIn(f'overrides/mods/{name}', z.namelist())
                listing = z.read('modlist.html').decode()
                self.assertIn('href="https://github.com/cc-tweaked/CC-Tweaked"', listing)
                self.assertIn('ComputerCraft Public License', listing)
                self.assertNotIn(282001, [f['projectID'] for f in json.loads(z.read('manifest.json'))['files']])

    def test_a_jar_older_than_src_warns(self):
        with tempfile.TemporaryDirectory() as d:
            jar = os.path.join(d, 'old.jar')
            open(jar, 'w').close()
            os.utime(jar, (0, 0))
            self.assertIn('older than the last commit touching src/', cf_pack.stale(jar))
            now = time.time() + 60
            os.utime(jar, (now, now))
            self.assertIsNone(cf_pack.stale(jar))


def sable_like(path, mod_id='sable', licence=True):
    with zipfile.ZipFile(path, 'w') as z:
        z.writestr('META-INF/neoforge.mods.toml', f'[[mods]]\nmodId="{mod_id}"\nversion="2.0.7"\n')
        if licence:
            z.writestr('LICENSE.md', 'PolyForm Shield License 1.0.0')
    return path


class OwnSable(unittest.TestCase):
    def build(self, d, **more):
        jar, out = os.path.join(d, 'void_reclaimer-test.jar'), os.path.join(d, 'pack.zip')
        with zipfile.ZipFile(jar, 'w') as z:
            z.writestr('x', 'x')
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            cf_pack.build(SimpleNamespace(jar=jar, out=out, minimal=True, with_cc=False, **more))
        return zipfile.ZipFile(out)

    def test_a_named_jar_takes_the_place_of_curseforges_sable(self):
        sable_id = next(e['projectID'] for e in cf_pack.read_lock()['files'] if e['mod'] == 'sable')
        with tempfile.TemporaryDirectory() as d:
            own = sable_like(os.path.join(d, 'sable-patched.jar'))
            with self.build(d, sable_jar=own, stock_sable=False) as z:
                self.assertIn('overrides/mods/sable-patched.jar', z.namelist())
                ids = [f['projectID'] for f in json.loads(z.read('manifest.json'))['files']]
                self.assertNotIn(sable_id, ids)
                self.assertEqual(len(cf_pack.chosen(cf_pack.read_lock(), True)) - 1, len(ids))
                listing = z.read('modlist.html').decode()
                self.assertIn('Sable (sable-patched.jar, inside the pack: a patched build, under the PolyForm Shield License 1.0.0', listing)
                self.assertNotIn('sable-neoforge-1.21.1-2.0.6.jar', listing)
            with self.build(d, sable_jar=None, stock_sable=False) as z:
                self.assertNotIn('overrides/mods/sable-patched.jar', z.namelist())
                self.assertIn(sable_id, [f['projectID'] for f in json.loads(z.read('manifest.json'))['files']])

    def test_the_machines_setting_is_read_and_stock_sable_wins(self):
        with tempfile.TemporaryDirectory() as d:
            own = sable_like(os.path.join(d, 'sable-patched.jar'))
            user = os.path.join(d, 'gradle.properties')
            with open(user, 'w') as f:
                f.write(f'# this machine\nsable_jar = {own}\n')
            self.assertEqual(own, cf_pack.own_sable(SimpleNamespace(sable_jar=None, stock_sable=False), user))
            self.assertIsNone(cf_pack.own_sable(SimpleNamespace(sable_jar=None, stock_sable=True), user))
            self.assertIsNone(cf_pack.own_sable(SimpleNamespace(sable_jar=None, stock_sable=False), os.path.join(d, 'none')))
            args = cf_pack_args(['server', '--stock-sable', '--sable-jar', own])
            self.assertTrue(args.stock_sable)
            self.assertEqual(own, args.sable_jar)

    def test_a_jar_that_is_not_sable_or_has_no_licence_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            for jar, why in ((sable_like(os.path.join(d, 'other.jar'), mod_id='create'), 'not a Sable jar'),
                             (sable_like(os.path.join(d, 'bare.jar'), licence=False), 'no LICENSE'),
                             (os.path.join(d, 'missing.jar'), 'is not a file')):
                with self.assertRaises(SystemExit) as e:
                    cf_pack.own_sable(SimpleNamespace(sable_jar=jar, stock_sable=False))
                self.assertIn(why, str(e.exception))


class Docker(unittest.TestCase):
    def test_off_unless_asked(self):
        self.assertFalse(cf_pack_args(['server']).docker)
        self.assertTrue(cf_pack_args(['server', '--docker']).docker)

    def test_cc_rides_along_unless_left_out(self):
        for cmd in ('build', 'server'):
            self.assertTrue(cf_pack_args([cmd]).with_cc)
            self.assertTrue(cf_pack_args([cmd, '--with-cc']).with_cc)
            self.assertFalse(cf_pack_args([cmd, '--no-cc']).with_cc)

    def test_the_compose_file_runs_the_folder_as_its_owner(self):
        y = cf_pack.compose(1234, 99)
        for line in ('image: eclipse-temurin:21-jre', '- ./:/server', 'user: "1234:99"', 'stop_grace_period: 2m',
                     '- "25565:25565"', 'JAVA_TOOL_OPTIONS: -XX:MaxRAMPercentage=75', 'restart: on-failure:3'):
            self.assertIn(line, y)
        self.assertNotIn('EULA', y.split('services:')[1], 'the compose file accepted the EULA')

    def test_a_stop_reaches_java_so_the_world_saves(self):
        """Run as `bash run.sh`, bash is the container's first process, takes Docker's stop and never passes it on: the server
        was killed unsaved after 10 s (2026-12-13). The command must exec java itself, from run.sh's own line."""
        y = cf_pack.compose(1000, 1000)
        command = next(l for l in y.splitlines() if l.strip().startswith('command:'))
        self.assertIn("exec java", command)
        self.assertIn('exec bash', command)
        self.assertNotIn('["bash", "run.sh"', command)
        with tempfile.TemporaryDirectory() as d:
            with open(os.path.join(d, 'run.sh'), 'w') as out:
                out.write('#!/usr/bin/env sh\n# a comment naming java\njava @user_jvm_args.txt @libraries/x/unix_args.txt "$@"\n')
            script = command.split('"-c", "')[1].rsplit(' && exec', 1)[0].replace("\\'", "'")
            subprocess.run(['bash', '-c', script], cwd=d, check=True)
            made = open(os.path.join(d, '.run-docker.sh')).read().splitlines()
            self.assertEqual('exec java @user_jvm_args.txt @libraries/x/unix_args.txt "$@"', made[2])
            self.assertEqual('# a comment naming java', made[1])

    @unittest.skipUnless(shutil.which('docker'), 'no docker here')
    def test_docker_compose_reads_it(self):
        with tempfile.TemporaryDirectory() as d:
            with open(os.path.join(d, 'docker-compose.yml'), 'w') as out:
                out.write(cf_pack.compose(1000, 1000))
            r = subprocess.run(['docker', 'compose', 'config', '-q'], cwd=d, capture_output=True, text=True, timeout=60)
            self.assertEqual(0, r.returncode, r.stderr)


def cf_pack_args(argv):
    """The parsed arguments main would act on, without acting."""
    seen = {}
    real = cf_pack.server, cf_pack.build
    cf_pack.server = cf_pack.build = lambda args: seen.setdefault('args', args)
    try:
        cf_pack.main(argv)
    finally:
        cf_pack.server, cf_pack.build = real
    return seen['args']


if __name__ == '__main__':
    unittest.main()
