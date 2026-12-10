#!/usr/bin/env python3
"""A save's chunks counted from its region files, read only (row n1202b-region-stats-tool).

    python3 tools/region_stats.py SAVE [DIMENSION]

SAVE is a world folder (the one holding level.dat). DIMENSION is a dimension id, such as minecraft:overworld or
void_reclaimer:deep_space; without one, every dimension the save has region files for is counted. For each dimension it prints
the chunks by their saved status (minecraft:full, minecraft:features and the like), and for each status: its chunks' sections
(the 16-block slices a chunk keeps, counted from its "sections" list), the bytes they take in the region files (as stored,
compressed) and the 4 KiB sectors they hold (a region file keeps each chunk in whole sectors, so a chunk of 5 KiB holds two).
A last line per dimension gives the region files, their size on disk and the sectors their headers and chunks hold.

Only the region/ folder is read (chunks' blocks); entities/ and poi/ are left out. Nothing is written. A chunk stored in a
separate .mcc file (over 1 MiB) is counted from that file. A chunk that cannot be read (an unknown compression, a cut file) is
counted under "unreadable".
"""
import gzip
import os
import struct
import sys
import zlib
from collections import OrderedDict

SECTOR = 4096
UNREADABLE = "unreadable"


class Stats:
    def __init__(self):
        self.chunks = 0
        self.sections = 0
        self.bytes = 0
        self.sectors = 0

    def add(self, sections, stored, sectors):
        self.chunks += 1
        self.sections += sections
        self.bytes += stored
        self.sectors += sectors


def region_folder(save, dimension):
    """The region folder of DIMENSION in SAVE: the overworld's at the save's top, the others under dimensions/NAMESPACE/PATH."""
    if dimension in ("minecraft:overworld", "overworld"):
        return os.path.join(save, "region")
    if dimension in ("minecraft:the_nether", "the_nether"):
        return os.path.join(save, "DIM-1", "region")
    if dimension in ("minecraft:the_end", "the_end"):
        return os.path.join(save, "DIM1", "region")
    namespace, _, path = dimension.partition(":")
    if not path:
        namespace, path = "minecraft", namespace
    return os.path.join(save, "dimensions", namespace, *path.split("/"), "region")


def dimensions(save):
    """Every dimension of SAVE with a region folder, the overworld first, then the rest by id."""
    found = []
    for dimension, folder in (("minecraft:overworld", "region"), ("minecraft:the_nether", os.path.join("DIM-1", "region")),
                              ("minecraft:the_end", os.path.join("DIM1", "region"))):
        if os.path.isdir(os.path.join(save, folder)):
            found.append(dimension)
    root = os.path.join(save, "dimensions")
    others = []
    if os.path.isdir(root):
        for here, dirs, _ in os.walk(root):
            if "region" in dirs:
                rel = os.path.relpath(here, root).split(os.sep)
                if len(rel) >= 2:
                    others.append(rel[0] + ":" + "/".join(rel[1:]))
            dirs[:] = [d for d in dirs if d != "region"]
    return found + sorted(others)


# The few NBT tags the reader needs to walk a chunk's top compound: it reads "Status" and the length of "sections", and skips the rest.
def _skip(data, pos, tag):
    if tag == 1:
        return pos + 1
    if tag == 2:
        return pos + 2
    if tag in (3, 5):
        return pos + 4
    if tag in (4, 6):
        return pos + 8
    if tag == 7:
        (n,) = struct.unpack_from(">i", data, pos)
        return pos + 4 + n
    if tag == 8:
        (n,) = struct.unpack_from(">H", data, pos)
        return pos + 2 + n
    if tag == 9:
        inner, n = struct.unpack_from(">bi", data, pos)
        pos += 5
        for _ in range(n):
            pos = _skip(data, pos, inner)
        return pos
    if tag == 10:
        while True:
            inner = data[pos]
            pos += 1
            if inner == 0:
                return pos
            (n,) = struct.unpack_from(">H", data, pos)
            pos = _skip(data, pos + 2 + n, inner)
    if tag == 11:
        (n,) = struct.unpack_from(">i", data, pos)
        return pos + 4 + 4 * n
    if tag == 12:
        (n,) = struct.unpack_from(">i", data, pos)
        return pos + 4 + 8 * n
    raise ValueError("unknown NBT tag %d" % tag)


def chunk_facts(nbt):
    """(status, sections) of a chunk's uncompressed NBT: its "Status" string and the length of its "sections" list."""
    if nbt[0] != 10:
        raise ValueError("not a compound")
    (n,) = struct.unpack_from(">H", nbt, 1)
    pos = 3 + n
    status, sections = None, 0
    while True:
        tag = nbt[pos]
        pos += 1
        if tag == 0:
            break
        (n,) = struct.unpack_from(">H", nbt, pos)
        name = nbt[pos + 2:pos + 2 + n].decode("utf-8", "replace")
        pos += 2 + n
        if name == "Status" and tag == 8:
            (length,) = struct.unpack_from(">H", nbt, pos)
            status = nbt[pos + 2:pos + 2 + length].decode("utf-8", "replace")
        elif name == "sections" and tag == 9:
            sections = struct.unpack_from(">i", nbt, pos + 1)[0]
        pos = _skip(nbt, pos, tag)
    return status or "no status", sections


def _inflate(kind, payload):
    if kind == 1:
        return gzip.decompress(payload)
    if kind == 2:
        return zlib.decompress(payload)
    if kind == 3:
        return payload
    raise ValueError("compression %d not read" % kind)


def read_region(path, into):
    """Adds each chunk of the region file at PATH to INTO (status -> Stats). Gives back the file's size and the sectors it holds."""
    with open(path, "rb") as file:
        data = file.read()
    if len(data) < 2 * SECTOR:
        return len(data), 0
    held = 2
    name = os.path.basename(path)
    parts = name.split(".")
    for index in range(1024):
        entry = struct.unpack_from(">I", data, index * 4)[0]
        offset, count = entry >> 8, entry & 0xFF
        if offset == 0 and count == 0:
            continue
        held += count
        start = offset * SECTOR
        try:
            length, kind = struct.unpack_from(">ib", data, start)
            kind &= 0xFF
            if kind & 0x80:
                x = int(parts[1]) * 32 + index % 32
                z = int(parts[2]) * 32 + index // 32
                with open(os.path.join(os.path.dirname(path), "c.%d.%d.mcc" % (x, z)), "rb") as outside:
                    payload = outside.read()
                stored = len(payload)
                kind &= 0x7F
            else:
                payload = data[start + 5:start + 4 + length]
                if len(payload) != length - 1:
                    raise ValueError("cut short")
                stored = length + 4
            status, sections = chunk_facts(_inflate(kind, payload))
        except (ValueError, OSError, struct.error, zlib.error, EOFError, IndexError):
            status, sections, stored = UNREADABLE, 0, 0
        into.setdefault(status, Stats()).add(sections, stored, count)
    return len(data), held


def count(folder):
    """(by status, region files, bytes on disk, sectors held) for a region folder."""
    by_status = {}
    files = size = sectors = 0
    for name in sorted(os.listdir(folder)) if os.path.isdir(folder) else []:
        if name.startswith("r.") and name.endswith(".mca"):
            got, held = read_region(os.path.join(folder, name), by_status)
            files += 1
            size += got
            sectors += held
    return by_status, files, size, sectors


def _kib(n):
    return "%.1f KiB" % (n / 1024.0)


def lines(dimension, by_status, files, size, sectors):
    out = []
    total = sum(s.chunks for s in by_status.values())
    out.append("%s: %d chunk%s in %d region file%s" % (dimension, total, "" if total == 1 else "s", files, "" if files == 1 else "s"))
    order = OrderedDict(sorted(by_status.items(), key=lambda item: (-item[1].chunks, item[0])))
    for status, stats in order.items():
        out.append("  %s: %d chunk%s, %d sections (%.1f a chunk), %s stored, %d sectors (%s, %.0f%% of them used)" % (
            status, stats.chunks, "" if stats.chunks == 1 else "s", stats.sections, stats.sections / stats.chunks, _kib(stats.bytes),
            stats.sectors, _kib(stats.sectors * SECTOR), 100.0 * stats.bytes / (stats.sectors * SECTOR) if stats.sectors else 0.0))
    out.append("  files: %s on disk, %d sectors held (2 a file for the headers)" % (_kib(size), sectors))
    return out


def main(argv):
    if len(argv) not in (2, 3) or argv[1] in ("-h", "--help"):
        print(__doc__.strip())
        return 0 if len(argv) == 2 else 2
    save = argv[1]
    if not os.path.isdir(save):
        print("no world folder at %s" % save, file=sys.stderr)
        return 2
    wanted = [argv[2]] if len(argv) == 3 else dimensions(save)
    if not wanted:
        print("no region files in %s" % save, file=sys.stderr)
        return 1
    for dimension in wanted:
        folder = region_folder(save, dimension)
        if not os.path.isdir(folder):
            print("%s: no region folder (%s)" % (dimension, folder), file=sys.stderr)
            return 1
        for line in lines(dimension, *count(folder)):
            print(line)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
