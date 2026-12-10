## Debug: debug held says whether the ground look and the push rest (held-rest-probe-push)

2026-12-10, a read-only debug readout under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1201g-held-rest-probe-push

## What was built
- `debug held` on a parked big body gains two lines after its rest line (`space/hold/HoldReadout.otherRest`): "  its look for the ground: ..." (`Hold.restProbe`) and "  its push out of the world's blocks: ..." (`Hold.restPush`), each "answered from its rest N times in a row", "at rest, the next answered from it" or "no rest kept, made anew each time", so a body whose move rests while one of the other two sweeps every tick shows. Read only: the readout reads the counts the rests already keep.
- The `debug held` row in `docs/debug-commands.md` says so; the backlog line is gone.

## Tests
- `HoldReadoutRestTest.theGroundLookAndThePushSayTheirOwnRests`: the three forms of each line.
- `ParkedRestGameTests.debugHeldSaysWhetherAParkedShuttleRestsAndWhy`: the resting Shuttle's readout has both lines, in order, each in one of the three forms; the log line "HOLD parked rest probe and push" says what they read.
- Faults (`tools/ship.sh --faults`): the push's line left out, a rest of one said as none; both caught.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): the GameTest holds that both lines are there and well formed, not whether a resting Shuttle's probe and push rest too, which is what the readout is for finding out.

Not seen in a client: chat lines of a debug command, read by the GameTest.
