## Rams shatter rock (i047 item 6, 2026-11-07)
- The owner liked "rams shattering rock is one tag line", so asteroid rock left `void_reclaimer:crash_proof` (`ModBlockTagsProvider`): a big body flying into rock fast enough breaks it, weakest first, by speed and the square root of mass, like any other block. Rock's hardness is 3, so a Ship breaks it below top speed. Mining by hand or with other tools still does nothing; only a crash or a drill-type part breaks rock. `CLAUDE.md` core design 6 and `docs/design/plans.md` say so.
- A rammed block keeps its full drop, as `machines-and-materials.md` already said for crashes.
- The same tag covers ship crashes and debris rocks, so a ship flown into an asteroid, and fast space-weather debris, also shatter rock. Loose fracture pieces are ships, so ramming one breaks its blocks too.
- Test: `CrashGameTests.aRamShattersRock` (it was `aCrashDoesNotDoADrillsWork`, which checked the opposite): a Ship at 0.7 of top speed into a wall of metallic rock breaks it. Fault-checked by putting the asteroid tag back.

## Decisions pending (for the owner)
- **What may shatter rock (i047 item 6):** asteroid rock left the `crash_proof` tag, so body rams, ship crashes and fast space-weather debris all break it, and it drops as usual. The narrower choices are rams only (a separate `ram_proof` tag), or rammed rock dropping nothing. Default: all three, with drops ("Rams shatter rock"). When this lands, the i047 line under "Ideas for the owner" loses "rams shattering rock is one tag line".

## Ideas for the owner
- **A recycle path for parts from an old body** (the T14 and its reviewer): a part whose issue number no longer fits could give a little dust back in the Replicator instead of sitting useless.
- **A debug command `body issue <player> [n]`** (the T14): it shows or sets the starter issue number, to test old-issue parts without dying.
