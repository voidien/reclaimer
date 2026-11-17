## 2026-11-16: far machine screens, PR 1a: the tag and the player's list (not merged)
The first half of PR 1 of "Next, far machine screens" (`docs/design/plans.md`):
- **The tag:** `#void_reclaimer:far_screens` holds our seven machines with screens (Fabricator, Station Core, Station Anchor, Probe Launcher, Gravity Generator, Artificial Mass, Data Monolith), and a pack can add its own.
- **The list:** `link/FarScreens` is the player's list of machine places, saved as the `far_screens` attachment and kept on death. A place joins once. Past 256 the oldest goes. A row it can't read (a dimension from a gone mod) is kept and written back.

**PR 1b, started at the stretch's end (WIP, on the same branch):** `link/FarScreenPlaces` adds a place when a player places a tagged machine (`BlockEvent.EntityPlaceEvent`) or right-clicks one by hand (`PlayerInteractEvent.RightClickBlock`; a sneaking player with something in hand uses the item, as vanilla does). A new row saves the player file at once (`Links.saveNow`), so a crash right after keeps it; it happens once a machine. `FarScreenPlaces.checked` drops a row only when a loaded chunk shows its block gone, like the relay list: a break event misses explosions, ships and other breakers, and an unloaded chunk says nothing. Restart test `RestartGameTests.aFarScreenListOutlivesACrash` (in `build.yml`'s `restart:` list).
Still to do before the merge: a GameTest for placing and right-clicking (and for `checked`: a broken block drops its row, an unloaded one keeps it), faults, `plans.md` step 1 marked done, then ship and the full CI straight after (saved data). Open for PR 2: a machine on a ship has a plot position, and another ship can take over a plot (as the relay list found).

Tests: `FarScreensTest` (3). Seen to fail by hand: with no eviction, the oldest stayed; reading every row as unread-free, "the row it couldn't read is kept" failed.
Not seen in a client: there is nothing to see yet.
