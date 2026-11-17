## 2026-11-16: far machine screens, PR 1: the tag and the player's list
PR 1 of "Next, far machine screens" (`docs/design/plans.md`):
- **The tag:** `#void_reclaimer:far_screens` holds our seven machines with screens (Fabricator, Station Core, Station Anchor, Probe Launcher, Gravity Generator, Artificial Mass, Data Monolith), and a pack can add its own.
- **The list:** `link/FarScreens` is the player's list of machine places, saved as the `far_screens` attachment and kept on death. A place joins once. Past 256 the oldest goes. A row it can't read (a dimension from a gone mod) is kept and written back.

**PR 1b (same branch):** `link/FarScreenPlaces` adds a place when a player places a tagged machine (`BlockEvent.EntityPlaceEvent`) or right-clicks one by hand (`PlayerInteractEvent.RightClickBlock`; a sneaking player with something in hand uses the item, as vanilla does). A new row saves the player file at once (`Links.saveNow`), so a crash right after keeps it; it happens once a machine. `FarScreenPlaces.checked` drops a row only when a loaded chunk shows its block gone, like the relay list: a break event misses explosions, ships and other breakers, and an unloaded chunk says nothing. Nothing reads the list yet (PR 2 opens the screens and calls `checked`).

Tests: `FarScreensTest` (3); GameTest `FarScreensGameTests.aMachineJoinsTheFarScreensListWhenPlacedOrOpenedByHand`; restart test `RestartGameTests.aFarScreenListOutlivesACrash` (in `build.yml`'s `restart:` list). Seen to fail by hand: with no eviction, the oldest stayed; reading every row as unread-free, "the row it couldn't read is kept" failed; with no save on a new row, "the crash lost the far screen place"; with no place hook, "a placed machine did not join"; with no loaded-chunk check, "a machine in a chunk that is not loaded left".
Not seen in a client: there is nothing to see yet.

Open for PR 2: a machine on a ship has a plot position, and another ship can take over a plot (as the relay list found).
