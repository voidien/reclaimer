#!/usr/bin/env python3
"""Tests tools/client-test/fresh_world.py on a made-up world in a throwaway folder: the NBT writes back byte for byte, and the new world
is named, survival, commands on, without the old player, with nothing generated."""
import gzip
import importlib.util
import os
import sys
import tempfile

here = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('fresh_world', os.path.join(here, 'client-test', 'fresh_world.py'))
fw = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fw)


def level(player=True):
    data = [[b'LevelName', fw.STRING, b'old'], [b'GameType', fw.INT, 1], [b'allowCommands', fw.BYTE, 1],
            [b'WorldGenSettings', fw.COMPOUND, [[b'seed', fw.LONG, 42]]],
            [b'GameRules', fw.COMPOUND, [[b'doDaylightCycle', fw.STRING, b'false']]],
            [b'Floats', fw.LIST, (fw.FLOAT, [b'\x3f\x80\x00\x00'])], [b'Longs', fw.LONG_ARRAY, b'\x00' * 16]]
    if player:
        data.append([b'Player', fw.COMPOUND, [[b'Health', fw.FLOAT, b'\x41\xa0\x00\x00']]])
    return fw.write_root(b'', fw.COMPOUND, [[b'Data', fw.COMPOUND, data]])


def main():
    raw = level()
    assert fw.write_root(*fw.read_root(raw)) == raw, 'level.dat must write back byte for byte'
    with tempfile.TemporaryDirectory() as saves:
        os.makedirs(os.path.join(saves, 'base', 'serverconfig'))
        os.makedirs(os.path.join(saves, 'base', 'region'))
        with gzip.open(os.path.join(saves, 'base', 'level.dat'), 'wb') as f:
            f.write(raw)
        target = fw.fresh(saves, 'base', 'made', seed=7)
        with gzip.open(os.path.join(target, 'level.dat'), 'rb') as f:
            _, _, root = fw.read_root(f.read())
        data = fw.entry(root, 'Data')[2]
        assert fw.entry(data, 'LevelName')[2] == b'made'
        assert fw.entry(data, 'GameType')[2] == 0, 'survival unless asked'
        assert fw.entry(data, 'allowCommands')[2] == 1
        assert fw.entry(data, 'Player') is None, 'the old player is gone'
        assert fw.entry(fw.entry(data, 'WorldGenSettings')[2], 'seed')[2] == 7
        assert fw.entry(data, 'GameRules')[2] == [[b'doDaylightCycle', fw.STRING, b'false']], 'everything else is kept'
        assert os.path.isdir(os.path.join(target, 'serverconfig')) and not os.path.exists(os.path.join(target, 'region')), 'nothing generated'
        try:
            fw.fresh(saves, 'base', 'made')
            raise AssertionError('a world that exists is not overwritten')
        except SystemExit:
            pass
    print('fresh_world: ok')


if __name__ == '__main__':
    main()
    sys.exit(0)
