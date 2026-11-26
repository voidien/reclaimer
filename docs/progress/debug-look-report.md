## A bare `debug look` only reports (2026-11-25, `debug-look-report`)
The owner's "Build it" of 2026-11-25 on Running page row `n1125d-debug-look-read-only`.
- **What changed:** `/void_reclaimer debug look` with no point turns nothing and takes no controls. The client says where its camera is, its yaw and pitch, what a click lands on, how far that is and the active tool's reach; with nothing in reach it names the first block along the view within 64 blocks and says it is out of reach. `debug look <pos>` is as it was. The payload gained one flag (`turn`).
- **Why:** the look with a point owns the view for about a second and cannot turn a held body all the way, which left the replay aiming blind in the andesite hollow.
- **Test:** `DebugLookTest.theBareLookSaysWhatAClickLandsOnAndWhetherTheToolReaches` (the line's three forms). Listed in `docs/debug-commands.md`.
- Not seen in a client yet: the replay of this stretch uses it and says in its own note whether it reads true. Debug only; nothing a player meets changed.
