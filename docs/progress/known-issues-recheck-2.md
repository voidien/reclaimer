## 2026-11-19: eight more known issues rechecked from the code
This is the second batch of `docs/known-issues.md` lines marked "not rechecked". The first batch was `known-issues-recheck`. On 2026-11-19 each line was read against the code on main (4c2850677).

Two lines were already fixed, so they are deleted:
- **"Solar Tracker: sky light on a Sable ship's plot is not checked, and it has no Ponder scene" (i149):** the tracker now reads `Sunlight.at`, which reads a block aboard a ship by its plot's light. `StationGameTests.sunlightReachesPanelsAndTrackersAboardAStation` lifts a tracker on a deck and turns it, and the tracker keeps turning. Its Ponder scene is "Turning Shafts by Sunlight" (`MachineScenes.solarTracker`).
- **"A dev run without CC: Tweaked crashes on server start" (addon workshop):** fixed on 2026-11-12 by i191 (`GameTestHolders` and `GameTestHoldersMixin`). It was seen working with `-PwithoutCC`.

Six lines are still true. Each now says "checked 2026-11-19" and gives the reason:
- **A parked body's boxes are built several times a tick:** `Holds.bigBody` builds them anew at each of its five calls.
- **A 500-block rock and a giant pull alike:** `NaturalGravity` gives every body `Rules.strength`, scaled only by the share left unmined.
- **The Anchor's chest:** the item capability is the whole `chest()`, and `PagedChestMenu.quickMoveStack` moves only into the page's slots.
- **The Anchor's "Not a station yet":** the screen's state 0 is its only line for a ship that is not a station.
- **The death screen's core charges and the respawn spot:** `DeathScreenCores` builds its list when the screen opens. The line also said "the spot above it", which is out of date. Respawn now takes `Tether.freeSpotNear` (above, then the sides, then below), and it still doesn't check whether the spot is dark or enclosed.
- **Mobs, drones and shells are not pulled into black holes:** `BlackHoleGravity.pullLoose` pulls only what `#void_reclaimer:pulled_by_black_holes` names, and `GForceMeter` counts the pull for players alone.

After this batch, 19 known issues still say "not rechecked". Most of them are about what a client shows or how flight feels, so reading the code can't settle them.

Not seen in a client: docs only, nothing in the game changes.
