#!/usr/bin/env python3
"""tools/pack/server_home.py: a home that never starts itself, and backups that read back (server-home). Offline, no server.

    python3 tools/test_server_home.py
"""
import datetime, gzip, os, stat, struct, subprocess, sys, tempfile, unittest, zlib

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'pack'))
import cf_pack  # noqa: E402
import server_home as home_tool  # noqa: E402

quiet = lambda *_: None


def region(path, good=True):
    """A region file with one chunk; not good: its packed bytes are spoiled."""
    packed = zlib.compress(b'a chunk' * 50)
    if not good:
        packed = packed[:6] + bytes(8) + packed[14:]
    body = struct.pack('>IB', len(packed) + 1, 2) + packed
    with open(path, 'wb') as f:
        f.write(struct.pack('>I', 2 << 8 | 1).ljust(8192, b'\0') + body.ljust(4096, b'\0'))


class Home(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory()
        self.addCleanup(t.cleanup)
        self.pack, self.home = os.path.join(t.name, 'pack'), os.path.join(t.name, 'a home')
        self.make_pack('1')
        home_tool.setup(self.home, self.pack, say=quiet)

    def make_pack(self, version):
        for d in ('mods', 'libraries'):
            os.makedirs(os.path.join(self.pack, d), exist_ok=True)
        for n in ('mods/mod.jar', 'libraries/lib.jar', 'run.sh', 'run.bat', 'user_jvm_args.txt'):
            self.write(self.pack, n, version)
        self.write(self.pack, 'docker-compose.yml', cf_pack.compose(1000, 1000))

    def write(self, base, name, text):
        path = os.path.join(base, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'w') as f:
            f.write(text)

    def read(self, name):
        with open(os.path.join(self.home, name)) as f:
            return f.read()

    def world(self, note='first', good=True):
        self.write(self.home, 'world/note', note)
        self.write(self.home, 'world/session.lock', 'x')
        with gzip.open(os.path.join(self.home, 'world/level.dat'), 'w') as f:
            f.write(b'level')
        os.makedirs(os.path.join(self.home, 'world/region'), exist_ok=True)
        region(os.path.join(self.home, 'world/region/r.0.0.mca'), good)

    def test_a_new_home_is_closed_and_its_eula_left_alone(self):
        p = home_tool.props(self.home)
        for key in ('online-mode', 'white-list', 'enforce-whitelist'):
            self.assertEqual('true', p[key], key)
        self.assertGreater(len(p['rcon.password']), 20)
        self.assertEqual(0o600, stat.S_IMODE(os.stat(os.path.join(self.home, 'server.properties')).st_mode))
        self.assertFalse(os.path.exists(os.path.join(self.home, 'eula.txt')), 'setup accepted the EULA')

    def test_the_server_comes_back_after_a_reboot_and_its_console_stays_here(self):
        y = self.read('docker-compose.yml')
        self.assertIn('restart: unless-stopped', y)
        self.assertIn('- "127.0.0.1:25575:25575"', y)
        self.assertIn('- "0.0.0.0:25565:25565"', y)
        self.assertNotIn('- "25565:25565"', y)

    def test_setup_leaves_a_folder_in_use_alone(self):
        with self.assertRaises(SystemExit):
            home_tool.setup(self.home, self.pack, say=quiet)

    def test_a_backup_comes_back_and_the_world_it_replaces_is_kept(self):
        self.world('first')
        name = home_tool.backup(self.home, say=quiet)
        self.world('second')
        home_tool.restore(self.home, name, say=quiet)
        self.assertEqual('first', self.read('world/note'))
        aside = os.listdir(os.path.join(self.home, 'replaced'))
        self.assertEqual(1, len(aside))
        self.assertEqual('second', self.read(f'replaced/{aside[0]}/note'))

    def test_a_backup_that_does_not_read_back_is_named_so_and_never_restored(self):
        self.world(good=False)
        with self.assertRaises(SystemExit) as e:
            home_tool.backup(self.home, say=quiet)
        self.assertIn('chunk 0', str(e.exception))
        bad = home_tool.backups(self.home)
        self.assertTrue(bad[0].endswith('-BAD.tar.gz'), bad)
        self.world('now')
        with self.assertRaises(SystemExit):
            home_tool.restore(self.home, bad[0], say=quiet)
        self.assertEqual('now', self.read('world/note'))

    def test_a_running_servers_world_is_not_replaced(self):
        self.world('live')
        name = home_tool.backup(self.home, say=quiet)
        hold = subprocess.Popen([sys.executable, '-c', 'import fcntl,sys\nf=open(sys.argv[1],"r+b")\nfcntl.lockf(f,fcntl.LOCK_EX)\nprint("held",flush=True)\nsys.stdin.read()',
                                 os.path.join(self.home, 'world/session.lock')], stdin=subprocess.PIPE, stdout=subprocess.PIPE)
        try:
            hold.stdout.readline()
            self.assertTrue(home_tool.running(self.home))
            for act in (lambda: home_tool.restore(self.home, name, say=quiet), lambda: home_tool.update(self.home, self.pack, say=quiet)):
                with self.assertRaises(SystemExit) as e:
                    act()
                self.assertIn('running', str(e.exception))
        finally:
            hold.communicate(b'')
        self.assertFalse(home_tool.running(self.home))

    def test_a_live_backup_turns_saves_on_again_even_when_the_copy_fails(self):
        self.world()
        said, real = [], (home_tool.running, home_tool.console, home_tool.copy_tree)
        home_tool.running, home_tool.console = lambda h: True, lambda h, c: said.append(c)
        def fail(*_):
            raise OSError('disk full')
        home_tool.copy_tree = fail
        try:
            with self.assertRaises(OSError):
                home_tool.backup(self.home, say=quiet)
        finally:
            home_tool.running, home_tool.console, home_tool.copy_tree = real
        self.assertEqual(['save-off', 'save-all flush', 'save-on'], said)
        self.assertEqual([], os.listdir(os.path.join(self.home, 'backups')))

    def test_an_update_swaps_the_mods_and_keeps_the_world_and_settings(self):
        self.world('mine')
        self.write(self.home, 'mods/gone.jar', 'a mod the new pack dropped')
        before = self.read('server.properties')
        self.make_pack('2')
        home_tool.update(self.home, self.pack, say=quiet)
        self.assertEqual('2', self.read('mods/mod.jar'))
        self.assertFalse(os.path.exists(os.path.join(self.home, 'mods/gone.jar')))
        self.assertEqual(('mine', before), (self.read('world/note'), self.read('server.properties')))
        self.assertEqual(1, len(home_tool.backups(self.home)))

    def test_what_is_kept(self):
        end = datetime.datetime(2026, 12, 23, 20)
        hourly = [end - datetime.timedelta(hours=h) for h in range(24 * 100)]
        kept = home_tool.keep(hourly)
        self.assertTrue(set(hourly[:24]) <= kept)
        self.assertEqual(14, len({t.date() for t in kept if t > end - datetime.timedelta(days=14)}))
        self.assertLessEqual(len(kept), 24 + 14 + 8)
        self.assertGreater(end - min(kept), datetime.timedelta(days=42), 'eight weeks, the oldest seven back')

    def test_the_timer_runs_the_homes_own_copy(self):
        service = self.read('systemd/void-reclaimer-backup.service')
        self.assertIn(f'"{self.home}/server_home.py" backup "{self.home}"', service)
        self.assertTrue(os.path.exists(os.path.join(self.home, 'server_home.py')))
        self.assertIn('OnCalendar=hourly', self.read('systemd/void-reclaimer-backup.timer'))


if __name__ == '__main__':
    unittest.main()
