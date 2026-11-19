## 2026-11-18: a holo-display shows its vessel's condition (block wear PR 8b)
The second part of PR 8, `wear-readout`.

- A new built-in holo readout, `wear` ("Vessel condition"; `display/ReadoutKinds.WEAR`, the formatter `display/Readouts.wear`). It reads the vessel the projector stands on, from the look `WearCensus` shares (8a), at most once a second:
  ```
  CONDITION
  Condition 77%
  Whole 6  Worn 2
  Damaged 1  Failing 1
  Missing 8 blocks
    Hull plating x4
    Viewport x2
    Deck grating x1
  ```
  - The condition is the share of stages left in its blocks that wear: whole 3, worn 2, damaged 1, failing none.
  - A vessel with no block that wears reads "No blocks that wear"; no ghosts, no "Missing" lines.
  - The three blocks most missing are named from their ids ("hull_plating" reads "Hull plating"), since the lines are English text made on the server, which knows no block's English name.
  - Off any vessel it says "Not aboard a vessel". A pin changes nothing: a pinned block of the projector's plot is on the same vessel.
  - It is picked as any readout is: sneak-use with an empty hand, a computer's `setSource`, or `/void_reclaimer holo <pos> source void_reclaimer:wear`. It is not one of the Display Link's machine readouts.
- Tests:
  - Unit test `ReadoutsTest.theWearReadoutCountsByStageAndNamesTheBlocksMostMissing`: the lines, the share, the most missing first, one block, every line within 48 characters.
  - GameTest `WearReadoutGameTests.aHoloProjectorAboardShowsItsVesselsCondition`: a projector built into a vessel with a whole and a damaged hull plating reads 67% and one missing after a third is broken off; one off any vessel says so.
- Checks:
  - Both tests, the 8a GameTest and fastTest pass.
  - Faults, 5 of 5 caught: the share's weights, the most missing not first, "1 blocks", nothing shown off a vessel, no missing blocks read.
- Lang: `holo_readout.void_reclaimer.wear` (runData).
- Docs: `docs/design/plans.md` (the built-in readouts, 8b done).

Seen in a client on 2026-11-18 (`drone-waiting-for`): "Not aboard a vessel" before assembly, then "Condition 80%", the counts, and after a spin "No blocks that wear", "Missing 5 blocks", "Hull plating x5".

## Decisions pending (for the owner)
- **The wear readout shows a condition share, the counts and the three blocks most missing** (Running row `n1118c-wear-holo-lines`). The share says at a glance how a vessel stands, and the missing names are what to bring. The other ways: the counts alone; or every missing kind, which fills the eight lines.
- **Off any vessel it says "Not aboard a vessel"** rather than going blank as a machine readout does with no machine (Running row `n1118c-wear-holo-off`). A blank projector reads as broken. The other way: blank.
