## A held pig steps up onto the world's slab beside its deck (2026-11-23, `world-sweep-step`)
Built from the known issue "the step where the world's blocks are beside a deck (`Holds.worldSweep`) is untested" (`docs/known-issues.md`, held bodies), the stretch's known-issues sweep (idea `t1123b-world-sweep-test` in `known-issues-recheck2`). A test only: no game code is changed.

- **The test.** `HeldRuleGameTests.aHeldPigStepsUpOntoTheWorldsSlabBesideItsDeck` (batch `held_world_step_beside_deck`, spot 580_000, 230, 3_000). A 7 x 7 deck, unturned, is built and assembled as a ship; then three by three world stone slabs are put flush against its east edge, their tops half a block above the deck's top (so within a pig's step of 0.6) and after the assembly, so they are the world's and not the ship's. A pig is held on the deck (`HeldDecks.heldAt`), settles, and walks east at 0.1 a tick for 30 ticks (`Hold.walk`). It must stand on the slabs, its feet 0.5 above the deck's plane and more than 3.6 along (the edge is at 3.5). Unturned, the body's box is on its frame's axis, so `Holds.sweep` takes the on-axis branch and, with the world's blocks near, `worldSweep` with the pig's `maxUpStep()` (`Holds.java` about 1969).
- **What it leaves.** One claim of the known issue is closed, the other three claims on the line stay: leaning over 40 degrees toward a step (turned sweeps), many held mobs, no sneak edge stop off the axis.

**Result.** The test passes: the pig settles on the deck, walks off its east edge and stands on the slabs, 5.000 along the deck and 0.500 above it (log line "World step beside a deck:", `tools/gametest.sh main aHeldPigStepsUpOntoTheWorldsSlab`, 2026-11-23). The known issue's claim holds up for the case it names; no game code is changed and no finding comes of it.

Seen to fail (`tools/fault.py`, 2026-11-23): `Holds.worldSweep`'s call gets a step of 0.0 in place of `step` (the pig's `maxUpStep()`): the test fails, "the pig did not walk off the deck onto the slabs", the pig stopped 3.050 along, at the slabs' face (1 of 1 faults caught, the baseline green first, the source restored). The `above` assertion has no fault of its own: any way that stops the climb fails the `along` one first.

Client look: not applicable, a GameTest of the server's held-body sweep; no screen, model or text is changed.

- Closes: t1123b-world-sweep-test
