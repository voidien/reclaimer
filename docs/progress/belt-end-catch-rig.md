## belt-end-catch-rig: test only: what catches the items at a belt's end, read from the game (2026-11-27)

Groundwork for row `n1127a-belt-end-catch` (still yours: whether and how the game teaches it). The replay of 2026-11-27 lost everything a first belt line made, twice, to things Create does without a word (findings 78 and 81). `BeltEndCatchGameTests` now holds the three shapes on a real Create belt turned by a motor, in deep space, with a nugget on it:

- `aChestPastABeltsEndCatchesNothing`: the nugget leaves the belt and hangs loose; the chest stays empty.
- `aFunnelPastABeltsEndTakesNothingAndTheItemWaits`: a funnel in the cell past the end, mouth toward the belt and set to put in: for 200 ticks the nugget waits on the belt and the chest behind the funnel stays empty.
- `aFunnelOverABeltsLastBlockFillsTheChest`: a funnel over the belt's last block, mouth back along the belt, on a chest one block up past the end: the nugget is in the chest.

A scene or Codex line about a belt's end can rest on these, and a Create update that changes one fails here first. Listed under "Rigs" in `docs/ponder-catalog.md` (built in code, no structure file, no scene). No game code changed.

Faults caught: 2 of 2, both in the test's own rig (the chest moved off the funnel: "0 in the chest, 1 on the belt"; the funnel moved out of the belt's way: "0 on the belt after 56 ticks"). The first test states a fact of Create's that nothing of ours can break, so it has no fault of its own.

Known issues: none.
