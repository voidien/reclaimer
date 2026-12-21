## 2026-12-21: what our poured fluids do to a body (`fluid-touch`)

The owner's answer of 2026-12-21 (`n1221h-fluid-touch`): touching a poured fluid does something, as lava, powder snow and honey do. Built on `fluid-blocks`.

- **Liquid Silicon burns** as lava does: vanilla's own `lavaHurt` (fire and 4 damage), so anything fireproof is unharmed. Water, the two gases and Purified Water do nothing.
- **Coolant Fluid slows and chills:** something in it keeps 0.8 of its speed each tick, and it freezes at half powder snow's pace (fully frozen after about twice powder snow's time; anything that cannot freeze is only slowed).
- **Bio-Nutrient Slurry slows as honey does:** 0.4 of its speed kept each tick.
- The slowing scales the velocity (a drag) and never zeroes it as a cobweb's stuck movement would, so momentum in zero-G is kept; it runs on both sides, as player movement is the client's.
- A touch acts once a tick however many of the fluid's blocks the body is in (`FluidTouch.Once`, keyed by identity: a singleplayer host's two copies of one entity are equal by id).
- **Nebulite Propellant burns away:** a source or flowing block beside fire or lava (in a loaded chunk; nothing is loaded to look) becomes fire, with flame and a fire-charge sound, and each Nebulite block beside it burns 2 ticks later, so a pool burns through block by block. The chain is a scheduled block tick, not the fire itself: vanilla fire with nothing to hold it in the void goes out the moment it is set, before its neighbours hear of it (the first test run burnt one block of three). Nothing else ignites.
- `machine/FluidTouch`, `machine/PouredFluidBlock`; `ModFluids` names each fluid's touch.
- Docs: `docs/design/machines-and-materials.md` (Poured into the world).
- Tests: unit `FluidTouchTest` (the frozen count, the once-a-tick rule); GameTests `FluidTouchGameTests` (silicon burns an armor stand and water does not; coolant slows and chills at half pace; slurry slows once a tick in two blocks; nebulite beside lava burns away, all three blocks, and coolant does not).
- Faults (`tools/fault.py`): 7 of 7 caught: silicon's burn gone, coolant's drag gone, the chill at powder snow's full pace (`FluidTouchTest`), a touch every block not once a tick (slurry), a neighbour's change not looked at (nebulite never lit), lava not a lighter, and the chain's scheduled tick gone (one block burnt of three).

Not seen in a client: the touches are speeds, fire and frozen ticks, measured in the GameTests; no text a player reads changed.

## Decisions pending (for the owner)
- `n1221i-fluid-touch-numbers` (question, built as recommended): coolant keeps 0.8 of the speed a tick and chills at half powder snow's pace; slurry keeps honey's 0.4.
- `n1221i-fluid-nebulite-fire` (question, built as recommended): Nebulite Propellant beside fire or lava becomes fire, block by block; it does not explode.
