#!/usr/bin/env python3
"""Makes a fresh singleplayer world for the headless client from an existing one's settings, without clicking through menus.

    python3 -I tools/client-test/fresh_world.py NAME [--from vrtest] [--seed N] [--creative]

It copies the base world's level.dat (its seed, game rules, mod list and Allow Commands), names it NAME, takes out the player who
played it (so you arrive as a new player), sets survival unless --creative, and leaves every dimension ungenerated. The base world's
serverconfig folder is copied too, so the mods behave the same. NAME must not exist yet. Used by tools/showcase.sh --fresh.
"""
import gzip
import io
import os
import shutil
import struct
import sys

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY = range(13)


def read_string(f):
    (length,) = struct.unpack('>H', f.read(2))
    return f.read(length)  # kept as bytes: Java's modified UTF-8 goes back out exactly as it came


def read_payload(f, tag):
    if tag == BYTE:
        return struct.unpack('>b', f.read(1))[0]
    if tag == SHORT:
        return struct.unpack('>h', f.read(2))[0]
    if tag == INT:
        return struct.unpack('>i', f.read(4))[0]
    if tag == LONG:
        return struct.unpack('>q', f.read(8))[0]
    if tag == FLOAT:
        return f.read(4)
    if tag == DOUBLE:
        return f.read(8)
    if tag == BYTE_ARRAY:
        (n,) = struct.unpack('>i', f.read(4))
        return f.read(n)
    if tag == STRING:
        return read_string(f)
    if tag == LIST:
        element = f.read(1)[0]
        (n,) = struct.unpack('>i', f.read(4))
        return (element, [read_payload(f, element) for _ in range(n)])
    if tag == COMPOUND:
        entries = []
        while True:
            child = f.read(1)[0]
            if child == END:
                return entries
            name = read_string(f)
            entries.append([name, child, read_payload(f, child)])
    if tag == INT_ARRAY:
        (n,) = struct.unpack('>i', f.read(4))
        return f.read(4 * n)
    if tag == LONG_ARRAY:
        (n,) = struct.unpack('>i', f.read(4))
        return f.read(8 * n)
    raise ValueError(f'unknown NBT tag {tag}')


def write_string(out, raw):
    out.write(struct.pack('>H', len(raw)))
    out.write(raw)


def write_payload(out, tag, value):
    if tag == BYTE:
        out.write(struct.pack('>b', value))
    elif tag == SHORT:
        out.write(struct.pack('>h', value))
    elif tag == INT:
        out.write(struct.pack('>i', value))
    elif tag == LONG:
        out.write(struct.pack('>q', value))
    elif tag in (FLOAT, DOUBLE):
        out.write(value)
    elif tag == BYTE_ARRAY:
        out.write(struct.pack('>i', len(value)))
        out.write(value)
    elif tag == STRING:
        write_string(out, value)
    elif tag == LIST:
        element, items = value
        out.write(bytes([element]))
        out.write(struct.pack('>i', len(items)))
        for item in items:
            write_payload(out, element, item)
    elif tag == COMPOUND:
        for name, child, payload in value:
            out.write(bytes([child]))
            write_string(out, name)
            write_payload(out, child, payload)
        out.write(bytes([END]))
    elif tag == INT_ARRAY:
        out.write(struct.pack('>i', len(value) // 4))
        out.write(value)
    elif tag == LONG_ARRAY:
        out.write(struct.pack('>i', len(value) // 8))
        out.write(value)
    else:
        raise ValueError(f'unknown NBT tag {tag}')


def read_root(data):
    f = io.BytesIO(data)
    tag = f.read(1)[0]
    name = read_string(f)
    return name, tag, read_payload(f, tag)


def write_root(name, tag, value):
    out = io.BytesIO()
    out.write(bytes([tag]))
    write_string(out, name)
    write_payload(out, tag, value)
    return out.getvalue()


def entry(compound, name):
    for item in compound:
        if item[0] == name.encode():
            return item
    return None


def set_value(compound, name, tag, value):
    found = entry(compound, name)
    if found is None:
        compound.append([name.encode(), tag, value])
    else:
        found[1], found[2] = tag, value


def fresh(saves, base, name, seed=None, creative=False):
    source = os.path.join(saves, base)
    target = os.path.join(saves, name)
    if os.path.exists(target):
        raise SystemExit(f'{target} exists already')
    with gzip.open(os.path.join(source, 'level.dat'), 'rb') as f:
        root_name, root_tag, root = read_root(f.read())
    data = entry(root, 'Data')[2]
    set_value(data, 'LevelName', STRING, name.encode())
    data[:] = [item for item in data if item[0] != b'Player']
    set_value(data, 'GameType', INT, 1 if creative else 0)
    set_value(data, 'allowCommands', BYTE, 1)
    if seed is not None:
        settings = entry(data, 'WorldGenSettings')
        if settings is not None:
            set_value(settings[2], 'seed', LONG, seed)
    os.makedirs(target)
    with gzip.open(os.path.join(target, 'level.dat'), 'wb') as f:
        f.write(write_root(root_name, root_tag, root))
    if os.path.isdir(os.path.join(source, 'serverconfig')):
        shutil.copytree(os.path.join(source, 'serverconfig'), os.path.join(target, 'serverconfig'))
    return target


def main(argv):
    args = list(argv)
    if not args or args[0].startswith('-'):
        print(__doc__)
        return 2
    name = args.pop(0)
    base, seed, creative = 'vrtest', None, False
    while args:
        flag = args.pop(0)
        if flag == '--from':
            base = args.pop(0)
        elif flag == '--seed':
            seed = int(args.pop(0))
        elif flag == '--creative':
            creative = True
        else:
            print(__doc__)
            return 2
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    print(fresh(os.path.join(root, 'run', 'saves'), base, name, seed, creative))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
