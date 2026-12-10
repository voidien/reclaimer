## Tools: tools/region_stats.py counts a save's chunks from its region files (region-stats-tool)

2026-12-10, a read-only tool under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1202b-region-stats-tool

## What was built
- `python3 tools/region_stats.py SAVE [DIMENSION]`: for one dimension or every one the save has region files for, the chunks by saved status, each status with its sections (the length of each chunk's sections list), bytes stored and 4 KiB sectors held (with the share of them used), then the region files' size and sectors. Pure Python with a small NBT walker that reads only `Status` and the length of `sections`; gzip, zlib and uncompressed chunks and `.mcc` overflow files; anything else counts as `unreadable`. Nothing written.
- On `run/saves/vrtest` (2.9 s): deep space keeps 254 sections a chunk and uses 26 to 28% of its sectors for every status (a whole 4 KiB sector for about 1 KiB of chunk), the Overworld 79% for its full chunks.
- `tools/verify.sh` runs its test when the tool changes; row in `docs/debug-commands.md`; the backlog line is gone.

## Tests
- `tools/test_region_stats.py` (4 tests): a region file written by the test with two full chunks (one padded past a sector), a features chunk stored uncompressed and one of an unknown compression, plus an Overworld file: statuses, sections, stored bytes and whole sectors counted; one dimension by id, every dimension with the Overworld first; a dimension with no region folder fails.
- Faults (`tools/fault.py`, run by `tools/ship.sh --faults` in its hold, which stops the ship on one not caught), 4 of 4 caught: one sector a chunk, the sections list not read, the Overworld's folder looked for in the wrong place, the status tag missed.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): only `region/` is read (blocks), not `entities/` or `poi/`, and sections are counted as listed (a section of air still counts), which is what a save keeps.

Not seen in a client: a command-line tool.
