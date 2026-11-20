## `debug blockwear` on the looked-at block, and `debug blockwear area` (2026-11-19)

The approved idea `n1117k-blockwear-look` (the owner, 2026-11-19, the ideas page). `debug blockwear` needed a position, which is hard to give for a block aboard a moving vessel, and it wore one block at a time.

- With no position, `debug blockwear`, `debug blockwear set <stage>` and `debug blockwear wear <stages>` act on the block the player looks at, within 64 blocks (`BlockWearDebug.looked`, a `player.pick` as `showcase what` does). Aboard a vessel, Sable hands the look's hit back in the vessel's own blocks, which is the position the commands take, so nothing is typed for a block of a moving vessel. A source that is no player, or a look that meets no block, is told to give a position.
- `debug blockwear area <radius> <stage|random>` (radius 1 to 8): every block that wears within that ball round the looked-at block is put at the stage (0 to 3), or each at a stage of its own at random, as `set` does: no event, nothing breaks. It says how many it set at each stage (`BlockWearDebug.area`).
- The forms with a position are as before.
- Test: GameTest `BlockWearGameTests.debugBlockwearActsOnTheLookedAtBlockAboardAVesselAndRoundIt`. A player looks at a vessel of four gondola hulls in a row, and a fifth on top of the third, from its west end:
  - the looked-at block is the vessel's west hull, in its own blocks (the look waits 10 ticks: Sable's pick meets a vessel only after it has had a tick);
  - the command `debug blockwear wear 1` wears that hull;
  - `debug blockwear area 2 3` puts the three hulls within two of it at failing and leaves the fourth and the one on top whole (that one stands inside the box round the ball, root 5 away, so a wrong distance check shows);
  - `area` at random sets all five, not all to one stage.
- Seen to fail: 4 of 4 faults caught (`tools/fault.py`): the look one block east, the ball one wider (the hull on top caught it), random always failing, `wear` on the block above the look.
- Not seen in a client: chat lines only; the look and the area are checked by the GameTest.
- Docs: `docs/debug-commands.md` (`debug blockwear`); `docs/approved-ideas.md` drops the row, and notes that `n1119o-repair-readout` is mostly built already (`debug drone` since block wear PR 8d, and `repair-status-line`): only what a repair drone is short of, shown on its mark, is left.
