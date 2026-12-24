#!/usr/bin/env python3
"""tools/pack/wg_home.py: one connection per player, reaching the game alone, its keys kept private (server-wireguard). Offline.

    python3 tools/test_wg_home.py
"""
import base64, os, re, stat, sys, tempfile, unittest

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'pack'))
import wg_home as wg  # noqa: E402

quiet = lambda *_: None


class Link(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory()
        self.addCleanup(t.cleanup)
        self.top, self.home = t.name, os.path.join(t.name, 'link')
        wg.setup(self.home, 'play.example.org', say=quiet)

    def read(self, *path):
        return open(os.path.join(self.home, *path)).read()

    def field(self, text, name):
        return re.findall(rf'^{name} = (.*)$', text, re.M)

    def test_the_two_ends_match(self):
        for name in ('Ann', 'Ben'):
            wg.add(self.home, name, say=quiet)
        server = self.read('wg-vr.conf')
        for i, name in enumerate(('Ann', 'Ben')):
            player, state = self.read('players', name + '.conf'), wg.load(self.home)
            self.assertEqual(self.field(player, 'PublicKey'), [state['pub']])
            self.assertEqual(self.field(player, 'PresharedKey')[0], self.field(server, 'PresharedKey')[i])
            self.assertEqual(self.field(server, 'PublicKey')[i], state['players'][name]['pub'])
            self.assertEqual(self.field(player, 'Address')[0], self.field(server, 'AllowedIPs')[i])
            self.assertEqual(self.field(player, 'Endpoint'), ['play.example.org:51820'])
        self.assertEqual(len(set(self.field(server, 'AllowedIPs'))), 2)
        self.assertEqual(len(set(self.field(server, 'PublicKey'))), 2)

    def test_a_player_routes_the_server_alone(self):
        wg.add(self.home, 'Ann', say=quiet)
        self.assertEqual(self.field(self.read('players', 'Ann.conf'), 'AllowedIPs'), ['10.77.0.1/32'])

    def test_the_server_lets_the_game_through_and_drops_the_rest(self):
        rules = self.field(self.read('wg-vr.conf'), 'PreUp')[0]
        self.assertRegex(rules, r'priority -300; .*iifname != "wg-vr" accept; ip daddr 10\.77\.0\.1 tcp dport 25565 accept; .*drop; }; }')

    def test_only_the_owner_reads_the_keys(self):
        wg.add(self.home, 'Ann', say=quiet)
        for path in ('', 'keys.json', 'wg-vr.conf', 'players/Ann.conf'):
            mode = stat.S_IMODE(os.stat(os.path.join(self.home, path)).st_mode)
            self.assertEqual(mode & 0o077, 0, path)

    def test_no_keys_in_a_checkout(self):
        os.makedirs(os.path.join(self.top, 'repo', '.git'))
        with self.assertRaises(SystemExit):
            wg.setup(os.path.join(self.top, 'repo', 'deep', 'link'), 'play.example.org', say=quiet)
        self.assertFalse(os.path.exists(os.path.join(self.top, 'repo', 'deep')))

    def test_a_second_setup_keeps_the_players(self):
        wg.add(self.home, 'Ann', say=quiet)
        before = self.read('keys.json')
        with self.assertRaises(SystemExit):
            wg.setup(self.home, 'other.example.org', say=quiet)
        self.assertEqual(self.read('keys.json'), before)

    def test_a_removed_player_is_gone_and_the_others_keep_theirs(self):
        for name in ('Ann', 'Ben'):
            wg.add(self.home, name, say=quiet)
        ben = self.read('players', 'Ben.conf')
        wg.remove(self.home, 'Ann', say=quiet)
        self.assertEqual(os.listdir(os.path.join(self.home, 'players')), ['Ben.conf'])
        self.assertNotIn('Ann', self.read('wg-vr.conf'))
        self.assertEqual(self.read('players', 'Ben.conf'), ben)
        wg.add(self.home, 'Cat', say=quiet)
        self.assertEqual(self.field(self.read('players', 'Cat.conf'), 'Address'), ['10.77.0.2/32'])

    def test_a_new_address_reaches_every_file(self):
        wg.add(self.home, 'Ann', say=quiet)
        key = self.field(self.read('players', 'Ann.conf'), 'PrivateKey')
        wg.move(self.home, '203.0.113.7:4000', say=quiet)
        self.assertEqual(self.field(self.read('players', 'Ann.conf'), 'Endpoint'), ['203.0.113.7:4000'])
        self.assertEqual(self.field(self.read('players', 'Ann.conf'), 'PrivateKey'), key)

    def test_what_is_refused(self):
        wg.add(self.home, 'Ann', say=quiet)
        for name in ('ann', '../Ann', 'a b', 'x\nPostUp = id'):
            with self.assertRaises(SystemExit, msg=name):
                wg.add(self.home, name, say=quiet)
        for host in ('', 'a b', 'host:0', 'host:port', 'x\ny'):
            with self.assertRaises(SystemExit, msg=host):
                wg.move(self.home, host, say=quiet)

    def test_a_key_is_32_bytes(self):
        for key in wg.key_pair():
            self.assertEqual(len(base64.b64decode(key)), 32)


if __name__ == '__main__':
    unittest.main()
