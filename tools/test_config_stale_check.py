#!/usr/bin/env python3
"""Tests for config_stale_check.py: python3 tools/test_config_stale_check.py"""
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import config_stale_check as check  # noqa: E402

CONFIG = '''public final class Config {
    public static final ModConfigSpec.IntValue CHEST_SLOTS;
    static {
        BUILDER.comment("Stations.").push("station");
        CHEST_SLOTS = BUILDER.comment("Slots in a chest.")
                .defineInRange("chestSlots", 16, 1, 512);
        STATION_ON = BUILDER.comment("Stations work.").define("enabled", true);
        BUILDER.pop();
        BUILDER.comment("Wear.").push("wear");
        WEAR_ON = BUILDER.define("enabled", true);
        WEAR_LOOK = BUILDER.defineEnum("look", Look.FANCY);
        toggle("wearSwarm", "The Swarm mends.");
        BUILDER.pop();
        BUILDER.comment("Air, its comment too long for one line.")
                .push("air");
        toggle("air", "Air.");
        AIR_RATE = BUILDER.defineInRange("airRate", 25, 0, 100);
        BUILDER.pop();
    }
}
'''
STALE = '''    static List<ChangedFlag> changedFlags() {
        return List.of(new ChangedFlag(Config.STATION_ON, false, "2026-11-13"));
    }
    static List<Changed> changed() {
        return List.of(new Changed(Config.CHEST_SLOTS, 27, "2026-11-11"),
                new Changed(Config.OTHER, 4_000, "2026-11-12"));
    }
'''


def diff(*lines):
    return '--- a/src/test/resources/config_defaults.txt\n+++ b/src/test/resources/config_defaults.txt\n@@ -1,3 +1,3 @@\n' + '\n'.join(lines) + '\n'


class Parse(unittest.TestCase):
    def test_a_value_changed_is_a_changed_default_and_an_option_added_or_gone_is_not(self):
        found = check.changed_defaults(diff('-station.chestSlots=27', '+station.chestSlots=16', '+station.newOne=3', '-station.goneOne=1',
                                            ' station.enabled=true'))
        self.assertEqual([('station.chestSlots', '27', '16')], found)

    def test_the_same_number_written_another_way_is_no_change(self):
        self.assertEqual([], check.changed_defaults(diff('-a.b=16', '+a.b=16.0', '-a.c=4000', '+a.c=4_000')))

    def test_options_map_to_their_fields_by_section_and_by_name(self):
        paths, names = check.fields_by_name(CONFIG)
        self.assertEqual('CHEST_SLOTS', paths['station.chestSlots'])
        self.assertEqual('STATION_ON', paths['station.enabled'])
        self.assertEqual('WEAR_ON', paths['wear.enabled'])
        self.assertEqual('WEAR_LOOK', paths['wear.look'])
        self.assertEqual({'STATION_ON', 'WEAR_ON'}, names['enabled'])
        self.assertEqual('TOGGLES.get("wearSwarm")', paths['wear.wearSwarm'])
        self.assertEqual({'TOGGLES.get("wearSwarm")'}, names['wearSwarm'])
        self.assertEqual('TOGGLES.get("air")', paths['air.air'], 'a section pushed on a line of its own')
        self.assertEqual('AIR_RATE', paths['air.airRate'])

    def test_entries_are_read_from_all_three_lists(self):
        self.assertEqual([('STATION_ON', 'false'), ('CHEST_SLOTS', '27'), ('OTHER', '4_000')], check.entries(STALE))


class Problems(unittest.TestCase):
    def test_a_changed_number_with_its_old_value_on_the_list_passes(self):
        self.assertEqual(([], []), check.problems(diff('-station.chestSlots=27', '+station.chestSlots=16'), CONFIG, STALE))

    def test_a_changed_number_with_no_entry_names_the_entry_to_add(self):
        missing, unsure = check.problems(diff('-station.chestSlots=32', '+station.chestSlots=16'), CONFIG, STALE)
        self.assertEqual([], unsure)
        self.assertEqual(1, len(missing))
        self.assertIn('new Changed(Config.CHEST_SLOTS, 32, "<today>") to ConfigStale.changed()', missing[0])

    def test_a_flag_is_a_changed_flag_and_a_name_a_changed_enum(self):
        missing, _ = check.problems(diff('-wear.enabled=false', '+wear.enabled=true', '-wear.look=PLAIN', '+wear.look=FANCY'), CONFIG, STALE)
        self.assertEqual(2, len(missing))
        self.assertIn('new ChangedFlag(Config.WEAR_ON, false, "<today>") to ConfigStale.changedFlags()', missing[0])
        self.assertIn('new ChangedEnum(Config.WEAR_LOOK, "PLAIN", "<today>") to ConfigStale.changedEnums()', missing[1])

    def test_an_entry_for_the_same_name_in_another_section_does_not_count(self):
        # STATION_ON was false: that entry says nothing of wear.enabled.
        missing, _ = check.problems(diff('-wear.enabled=false', '+wear.enabled=true'), CONFIG, STALE)
        self.assertEqual(1, len(missing))
        self.assertIn('Config.WEAR_ON', missing[0])

    def test_an_option_with_no_field_is_only_warned_about(self):
        missing, unsure = check.problems(diff('-wear.madeElsewhere=false', '+wear.madeElsewhere=true'), CONFIG, STALE)
        self.assertEqual([], missing)
        self.assertEqual(1, len(unsure))
        self.assertIn('wear.madeElsewhere changed from false to true', unsure[0])

    def test_a_toggle_changed_with_no_entry_fails_until_its_entry_is_added(self):
        # Known issue L218: a feature toggle has no field, so it was only warned about.
        missing, unsure = check.problems(diff('-wear.wearSwarm=false', '+wear.wearSwarm=true'), CONFIG, STALE)
        self.assertEqual([], unsure)
        self.assertEqual(1, len(missing))
        self.assertIn('new ChangedFlag(Config.TOGGLES.get("wearSwarm"), false, "<today>") to ConfigStale.changedFlags()', missing[0])
        with_entry = STALE.replace('new ChangedFlag(Config.STATION_ON, false, "2026-11-13")',
                                   'new ChangedFlag(Config.STATION_ON, false, "2026-11-13"), new ChangedFlag(Config.TOGGLES.get( "wearSwarm" ), false, "2026-11-30")')
        self.assertEqual(([], []), check.problems(diff('-wear.wearSwarm=false', '+wear.wearSwarm=true'), CONFIG, with_entry))
        self.assertIn(('TOGGLES.get("wearSwarm")', 'false'), check.entries(with_entry))


CLIENT_CONFIG = '''public final class ClientConfig {
    static {
        BUILDER.push("sensor");
        COCKPIT_CAMERA = BUILDER.comment("The camera.")
                .define("cockpitCamera", true);
        BUILDER.pop();
    }
}
'''
CLIENT_STALE = '''    public static List<ConfigStale.ChangedFlag> changedFlags() {
        return List.of(new ConfigStale.ChangedFlag(ClientConfig.COCKPIT_CAMERA, false, "2026-12-18"));
    }
'''


class TheClientConfig(unittest.TestCase):
    """The client config's snapshot is held against ClientConfigStale's lists, whose entries name ClientConfig fields."""

    def test_a_client_entry_counts_and_a_missing_one_names_the_client_list(self):
        change = diff('-sensor.cockpitCamera=false', '+sensor.cockpitCamera=true')
        self.assertEqual(([], []), check.problems(change, CLIENT_CONFIG, CLIENT_STALE, 'ClientConfig', 'ClientConfigStale'))
        missing, unsure = check.problems(change, CLIENT_CONFIG, 'return List.of();', 'ClientConfig', 'ClientConfigStale')
        self.assertEqual([], unsure)
        self.assertEqual(1, len(missing))
        self.assertIn('new ConfigStale.ChangedFlag(ClientConfig.COCKPIT_CAMERA, false, "<today>") to ClientConfigStale.changedFlags()', missing[0])

    def test_a_common_entry_does_not_count_for_the_client(self):
        self.assertEqual([], check.entries(CLIENT_STALE))
        self.assertEqual([('COCKPIT_CAMERA', 'false')], check.entries(CLIENT_STALE, 'ClientConfig'))

    def test_the_real_client_files_map(self):
        root = HERE.parent
        snapshot_path, config_path, stale_path, owner, _ = check.SETS[1]
        paths, names = check.fields_by_name((root / config_path).read_text(encoding='utf-8'))
        self.assertTrue((root / stale_path).exists())
        self.assertEqual([], [field for field, _ in check.entries((root / stale_path).read_text(encoding='utf-8'), owner)
                              if field not in set(paths.values())])
        snapshot = [line.split('=', 1)[0] for line in (root / snapshot_path).read_text(encoding='utf-8').splitlines()
                    if '=' in line and not line.startswith('#')]
        self.assertTrue(snapshot)
        self.assertEqual([], [path for path in snapshot if path not in paths], 'client options the parser cannot place')


class TheRealFiles(unittest.TestCase):
    """The parser keeps up with the real Config.java: every field ConfigStale names is found at a path, and nearly every snapshot line."""

    def test_the_real_config_maps(self):
        root = HERE.parent
        config = (root / check.CONFIG).read_text(encoding='utf-8')
        paths, names = check.fields_by_name(config)
        fields = set(paths.values())
        named = check.entries((root / check.STALE).read_text(encoding='utf-8'))
        self.assertTrue(named, 'ConfigStale.java names no entry: the ENTRY pattern no longer reads it')
        self.assertEqual([], [field for field, _ in named if field not in fields])
        snapshot = [line.split('=', 1)[0] for line in (root / check.SNAPSHOT).read_text(encoding='utf-8').splitlines()
                    if '=' in line and not line.startswith('#')]
        found = [path for path in snapshot if path in paths or path.rsplit('.', 1)[-1] in names]
        self.assertGreater(len(found), 0.9 * len(snapshot), 'the parser finds too few of the snapshot\'s options in Config.java')


class OnARepository(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.cwd = os.getcwd()
        os.chdir(self.dir.name)
        self.git('init', '-q', '-b', 'main')
        self.write(check.CONFIG, CONFIG)
        self.write(check.STALE, STALE)
        self.write(check.SNAPSHOT, 'station.chestSlots=27\nwear.enabled=true\n')
        self.git('add', '-A')
        self.git('commit', '-q', '-m', 'root')

    def tearDown(self):
        os.chdir(self.cwd)
        self.dir.cleanup()

    def git(self, *args):
        subprocess.run(['git', '-c', 'user.name=t', '-c', 'user.email=t@t', *args], check=True, capture_output=True)

    def write(self, path, text):
        pathlib.Path(path).parent.mkdir(parents=True, exist_ok=True)
        pathlib.Path(path).write_text(text, encoding='utf-8')

    def run_tool(self):
        return subprocess.run([sys.executable, str(HERE / 'config_stale_check.py'), 'main'], capture_output=True, text=True)

    def test_no_change_passes(self):
        self.assertEqual(0, self.run_tool().returncode)

    def test_a_default_changed_with_no_entry_fails_until_its_entry_is_added(self):
        self.write(check.SNAPSHOT, 'station.chestSlots=27\nwear.enabled=false\n')
        result = self.run_tool()
        self.assertEqual(1, result.returncode, result.stdout)
        self.assertIn('FAIL: wear.enabled', result.stdout)
        self.write(check.STALE, STALE.replace('List.of(new ChangedFlag(Config.STATION_ON, false, "2026-11-13"))',
                                              'List.of(new ChangedFlag(Config.STATION_ON, false, "2026-11-13"), '
                                              'new ChangedFlag(Config.WEAR_ON, true, "2026-11-29"))'))
        result = self.run_tool()
        self.assertEqual(0, result.returncode, result.stdout)

    def test_a_client_default_changed_with_no_entry_fails_until_its_entry_is_added(self):
        snapshot, config_path, stale_path, _, _ = check.SETS[1]
        self.write(config_path, CLIENT_CONFIG)
        self.write(stale_path, 'return List.of();')
        self.write(snapshot, 'sensor.cockpitCamera=false\n')
        self.git('add', '-A')
        self.git('commit', '-q', '-m', 'client')
        self.write(snapshot, 'sensor.cockpitCamera=true\n')
        result = self.run_tool()
        self.assertEqual(1, result.returncode, result.stdout)
        self.assertIn('FAIL: sensor.cockpitCamera', result.stdout)
        self.write(stale_path, CLIENT_STALE)
        result = self.run_tool()
        self.assertEqual(0, result.returncode, result.stdout)


if __name__ == '__main__':
    unittest.main()
