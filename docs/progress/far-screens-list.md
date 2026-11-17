## 2026-11-16: far machine screens, PR 1a: the tag and the player's list (not merged)
The first half of PR 1 of "Next, far machine screens" (`docs/design/plans.md`):
- **The tag:** `#void_reclaimer:far_screens` holds our seven machines with screens (Fabricator, Station Core, Station Anchor, Probe Launcher, Gravity Generator, Artificial Mass, Data Monolith), and a pack can add its own.
- **The list:** `link/FarScreens` is the player's list of machine places, saved as the `far_screens` attachment and kept on death. A place joins once. Past 256 the oldest goes. A row it can't read (a dimension from a gone mod) is kept and written back.

Nothing writes the list yet. Left for PR 1b: add a place when a tagged machine is placed or opened by hand, drop it when its block is gone, and a restart test that the list outlives a crash. The full CI follows that merge.

Tests: `FarScreensTest` (3). Seen to fail by hand: with no eviction, the oldest stayed; reading every row as unread-free, "the row it couldn't read is kept" failed.
Not seen in a client: there is nothing to see yet.
