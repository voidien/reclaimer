## Tooling: debug blackhole shows the inner band (2026-12-09, n1201d-debug-blackhole-band)

Closes: n1201d-debug-blackhole-band

- `debug blackhole` adds a line on the nearest black hole's inner band, where bodies wear: its outer side (from the centre and past the
  edge), how far out the body's middle is and how deep in the band, the wear a second there, and whether the body is spared and why
  (creative, spectating, dying, carried; "no body" from a command block). `BlackHoleBodyTides.bandLine`, pure; `sparedBy` is now the one
  check the wear itself reads too, so the readout cannot drift from it (same four conditions, same result). Read-only.
- Tests: `BlackHoleBodyTidesTest` (unit): the line at the edge, halfway in and spared, outside the band, with the wear off, and each of
  the four reasons to be spared.
- Seen to fail (tools/fault.py, 3 of 3 caught): the depth measured from the centre, not the edge; "dying" dropped from `sparedBy` (the wear's own check too); the outer side's distance past the edge written as from the centre.
- Listed in `docs/debug-commands.md` (`debug blackhole`); its backlog line deleted.
- Not seen in a client: a chat line of a debug command, read by the unit test.
- Known issues: none.

## Decisions pending (for the owner)

- Decided alone, yours to undo (n1209m-da-blackhole-band-from): the band line measures from the body's middle against the hole
  `debug blackhole` names (the nearest within three regions), as the wear measures from the body's middle; reason: one hole per readout.
