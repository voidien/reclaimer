## Railguns: debug railguns lists the Cargo Relays in orbit (2026-12-09, relays-readout)

- From n1209f-idea-relays-readout (the owner, "Build it", 2026-12-09).
- `debug/RelayReadout`: after the crates in flight, `debug railguns` now lists the Cargo Relays in orbit, read from deep space's list whichever level it runs in: how many, how many rows can't be read (kept as saved), and for each its full id, its railgun's and catcher's dimension and place, its life left in ticks ("never wears" for one launched with a life of 0) and how long ago it was launched. Read-only. Listed in `docs/debug-commands.md`.
- Tests: `RelayReadoutTest` (2 unit): each relay's line, the count with rows that can't be read, one and many. `RelaysReadoutGameTests.debugRailgunsListsTheRelaysInOrbit`: a relay launched for a railgun and a catcher no other test uses is listed with its id, ends and life, and is gone once taken out of orbit.
- Seen to fail (`tools/fault.py`, 4 of 4 caught, baselines green): the relays left out of the command ("debug railguns did not list relay ..."), every relay read as never wearing ("the relay's life, 1440000 ticks of life left, not in: ...") (the GameTest); the age taken as the launch time, the unread count shown only past one (`RelayReadoutTest`).
- Not seen in a client: a debug command's chat lines (no rule stated to a player); the GameTest reads them.
- Known issues: none.

## Decisions pending
- n1209m-da-relays-readout-lines: the relays go under the crates in `debug railguns` (no new command), with the full id so a computer or a later relay PR can use it as it is.
