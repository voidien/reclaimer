#!/usr/bin/env python3
"""Writes the relic structure templates from the text layers in tools/relic_templates/, so a wreck can be read and reviewed.

    python3 tools/relic_templates.py            writes every .nbt
    python3 tools/relic_templates.py --check    says if any .nbt is out of date, for tools/verify.sh

A template's file gives its legend, one letter per block with its properties if any, and what its block entity saves (words only), as
block[facing=north]{LootTable=ns:path}, then its layers from the bottom up. In a layer each row runs north
to south and each column west to east, between two bars so no editor trims it. A dot is air, written over whatever is there, so a wreck buried in rock keeps
its rooms. A space is nothing, and leaves what is there. "layer x3" repeats a layer. The Structure Block makes the same files, for anyone who would
rather build in game.
"""
import gzip
import io
import pathlib
import re
import struct
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOURCES = ROOT / 'tools' / 'relic_templates'
TARGETS = {
    SOURCES: ROOT / 'src/main/resources/data/void_reclaimer/structure/relic',
    SOURCES / 'test': ROOT / 'src/main/resources/gametest_pack/data/void_reclaimer_test/structure/relic',
}
# Minecraft 1.21.1. The game brings a template from any older version up to date when it loads it.
DATA_VERSION = 3955
TAG_END, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 8, 9, 10


def write_string(out, text):
    data = text.encode('utf-8')
    out.write(struct.pack('>H', len(data)))
    out.write(data)


def write_payload(out, tag, value):
    if tag == TAG_INT:
        out.write(struct.pack('>i', value))
    elif tag == TAG_STRING:
        write_string(out, value)
    elif tag == TAG_COMPOUND:
        for key, (inner, item) in value.items():
            out.write(bytes([inner]))
            write_string(out, key)
            write_payload(out, inner, item)
        out.write(bytes([TAG_END]))
    elif tag == TAG_LIST:
        inner, items = value
        out.write(bytes([inner if items else TAG_END]))
        out.write(struct.pack('>i', len(items)))
        for item in items:
            write_payload(out, inner, item)


def ints(*values):
    return TAG_LIST, (TAG_INT, list(values))


def parse(path):
    legend, layers, layer, repeat = {'.': 'minecraft:air'}, [], None, 1
    for number, raw in enumerate(path.read_text().splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith('#'):
            continue
        entry = re.fullmatch(r'(\S) = (\S+)', line)
        header = re.fullmatch(r'layer(?: x(\d+))?', line)
        if entry:
            legend[entry.group(1)] = entry.group(2)
        elif header:
            if layer is not None:
                layers.extend([layer] * repeat)
            layer, repeat = [], int(header.group(1) or 1)
        elif line.startswith('|') and line.endswith('|') and layer is not None:
            layer.append(line[1:-1])
        else:
            sys.exit(f'{path}:{number}: what is this? {line!r}')
    layers.extend([layer] * repeat)
    return legend, layers


BLOCK = re.compile(r'([^\[{]+)(?:\[([^\]]*)\])?(?:\{([^}]*)\})?')


def pairs(text):
    return TAG_COMPOUND, {key: (TAG_STRING, value) for key, value in (pair.split('=') for pair in text.split(','))}


def block_state(block):
    match = BLOCK.fullmatch(block)
    state = {'Name': (TAG_STRING, match.group(1))}
    if match.group(2):
        state['Properties'] = pairs(match.group(2))
    return state


def template(path):
    legend, layers = parse(path)
    depth, width = len(layers[0]), len(layers[0][0])
    palette, blocks = [], []
    used = {}
    for y, layer in enumerate(layers):
        if len(layer) != depth or any(len(row) != width for row in layer):
            sys.exit(f'{path}: layer {y} is not {width} by {depth}')
        for z, row in enumerate(layer):
            for x, letter in enumerate(row):
                if letter == ' ':
                    continue
                if letter not in legend:
                    sys.exit(f'{path}: layer {y} has a {letter!r} that the legend does not')
                if letter not in used:
                    used[letter] = len(palette)
                    palette.append(block_state(legend[letter]))
                placed = {'pos': ints(x, y, z), 'state': (TAG_INT, used[letter])}
                saved = BLOCK.fullmatch(legend[letter]).group(3)
                if saved:
                    placed['nbt'] = pairs(saved)
                blocks.append(placed)
    root = {
        'DataVersion': (TAG_INT, DATA_VERSION),
        'size': ints(width, len(layers), depth),
        'palette': (TAG_LIST, (TAG_COMPOUND, palette)),
        'blocks': (TAG_LIST, (TAG_COMPOUND, blocks)),
        'entities': (TAG_LIST, (TAG_COMPOUND, [])),
    }
    raw = io.BytesIO()
    raw.write(bytes([TAG_COMPOUND]))
    write_string(raw, '')
    write_payload(raw, TAG_COMPOUND, root)
    out = io.BytesIO()
    # No time in the header, so the same text always makes the same file.
    with gzip.GzipFile(filename='', fileobj=out, mode='wb', mtime=0) as packed:
        packed.write(raw.getvalue())
    return out.getvalue()


def main():
    check = '--check' in sys.argv[1:]
    stale = []
    for source, target in TARGETS.items():
        for path in sorted(source.glob('*.txt')):
            data = template(path)
            file = target / (path.stem + '.nbt')
            if file.exists() and file.read_bytes() == data:
                continue
            stale.append(str(file.relative_to(ROOT)))
            if not check:
                target.mkdir(parents=True, exist_ok=True)
                file.write_bytes(data)
    if check and stale:
        sys.exit('out of date, run python3 tools/relic_templates.py: ' + ', '.join(stale))
    if stale:
        print('wrote', *stale)


if __name__ == '__main__':
    main()
