#!/usr/bin/env python3
"""tools/region_stats.py on a tiny region file written here: chunks by status, sections, stored bytes and whole sectors."""
import contextlib
import io
import os
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import region_stats  # noqa: E402


def _name(name):
    raw = name.encode()
    return struct.pack(">H", len(raw)) + raw


def chunk_nbt(status, sections, padding=0):
    """A chunk's top compound: a few tags the reader must skip, its Status, a sections list of SECTIONS compounds, and filler."""
    body = b""
    body += bytes([3]) + _name("DataVersion") + struct.pack(">i", 3955)
    body += bytes([4]) + _name("LastUpdate") + struct.pack(">q", 12)
    body += bytes([12]) + _name("Heightmap") + struct.pack(">i", 2) + struct.pack(">qq", 1, 2)
    section = bytes([1]) + _name("Y") + bytes([0]) + bytes([7]) + _name("data") + struct.pack(">i", 3) + b"abc" + bytes([0])
    body += bytes([9]) + _name("sections") + bytes([10]) + struct.pack(">i", sections) + section * sections
    body += bytes([8]) + _name("Status") + _name(status)
    body += bytes([10]) + _name("structures") + bytes([11]) + _name("ints") + struct.pack(">i", 1) + struct.pack(">i", 5) + bytes([0])
    # Incompressible filler, so a chunk can be made to span several sectors.
    body += bytes([7]) + _name("filler") + struct.pack(">i", padding) + os.urandom(padding)
    return bytes([10]) + _name("") + body + bytes([0])


def write_region(path, chunks):
    """Writes a region file with CHUNKS, a list of (index, nbt or raw stored bytes with a compression byte)."""
    header = bytearray(2 * 4096)
    data = bytearray()
    sector = 2
    for index, stored in chunks:
        blob = struct.pack(">i", len(stored)) + stored
        count = (len(blob) + 4095) // 4096
        blob += bytes(count * 4096 - len(blob))
        struct.pack_into(">I", header, index * 4, sector << 8 | count)
        data += blob
        sector += count
    with open(path, "wb") as file:
        file.write(bytes(header) + bytes(data))


def zlib_chunk(nbt):
    return bytes([2]) + zlib.compress(nbt)


class RegionStatsTest(unittest.TestCase):
    def setUp(self):
        self.save = tempfile.mkdtemp()
        self.space = os.path.join(self.save, "dimensions", "void_reclaimer", "deep_space", "region")
        os.makedirs(self.space)
        os.makedirs(os.path.join(self.save, "region"))
        write_region(os.path.join(self.space, "r.0.0.mca"), [
            (0, zlib_chunk(chunk_nbt("minecraft:full", 24))),
            (1, zlib_chunk(chunk_nbt("minecraft:full", 24, padding=6000))),
            (33, bytes([3]) + chunk_nbt("minecraft:features", 3)),
            (40, bytes([9]) + b"what"),
        ])
        write_region(os.path.join(self.save, "region", "r.-1.0.mca"), [(5, zlib_chunk(chunk_nbt("minecraft:empty", 0)))])

    def run_tool(self, *args):
        out = io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(io.StringIO()):
            status = region_stats.main(["region_stats.py", self.save, *args])
        return status, out.getvalue().splitlines()

    def test_counts_chunks_by_status_with_sections_bytes_and_sectors(self):
        by_status, files, size, sectors = region_stats.count(self.space)
        self.assertEqual(files, 1)
        full = by_status["minecraft:full"]
        self.assertEqual((full.chunks, full.sections), (2, 48))
        # The padded chunk spans two sectors, the small one one: whole sectors, never shared.
        self.assertEqual(full.sectors, 3)
        features = by_status["minecraft:features"]
        self.assertEqual((features.chunks, features.sections, features.sectors), (1, 3, 1))
        self.assertEqual(features.bytes, len(chunk_nbt("minecraft:features", 3)) + 1 + 4)
        self.assertEqual(by_status[region_stats.UNREADABLE].chunks, 1)
        self.assertEqual(sectors, 2 + 3 + 1 + 1)
        self.assertEqual(size, os.path.getsize(os.path.join(self.space, "r.0.0.mca")))

    def test_one_dimension_by_its_id(self):
        status, lines = self.run_tool("void_reclaimer:deep_space")
        self.assertEqual(status, 0)
        self.assertEqual(lines[0], "void_reclaimer:deep_space: 4 chunks in 1 region file")
        self.assertTrue(lines[1].startswith("  minecraft:full: 2 chunks, 48 sections (24.0 a chunk), "), lines)
        self.assertIn(", 3 sectors (12.0 KiB, ", lines[1])
        self.assertTrue(any(line.startswith("  unreadable: 1 chunk,") for line in lines), lines)

    def test_every_dimension_the_overworld_first(self):
        status, lines = self.run_tool()
        self.assertEqual(status, 0)
        heads = [line for line in lines if not line.startswith("  ")]
        self.assertEqual(heads, ["minecraft:overworld: 1 chunk in 1 region file", "void_reclaimer:deep_space: 4 chunks in 1 region file"])

    def test_a_dimension_with_no_region_folder_fails(self):
        status, _ = self.run_tool("minecraft:the_end")
        self.assertEqual(status, 1)


if __name__ == "__main__":
    unittest.main()
