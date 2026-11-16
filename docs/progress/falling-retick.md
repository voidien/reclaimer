## Held falling blocks fall when a field lights under them (2026-11-16)

The owner's yes of 2026-11-16 (the briefing, "Re-tick held falling blocks"): the idea from `floor-sand-after-lit`.

- `space/HeldFalling` (new): `FallingBlockMixin` cancels a falling block's one scheduled tick while its spot is zero-G, and now tells `HeldFalling.hold`; when a generator lights, switches, is set anew, is placed or is removed (`GravityFields.changed`, `add`, `remove`), the level's next tick (`LevelTickEvent.Post`) goes through the noted blocks and schedules the tick (2, as vanilla places one) of each whose spot is not zero-G now. A block that is no longer a falling block is forgotten.
- Kept in memory, the latest 4,096 blocks of a level, cleared on level unload. A block held before a restart is not noted and falls when something next disturbs it, as before. A field that moves (a generator on a ship) starts no sweep: its pose changes every tick.
- `GravityGameTests.aHeldSandFallsWhenAGeneratorLightsUnderIt`: sand placed with no field stays and is noted; a generator placed under it lets it fall onto the floor and it is forgotten.
- `docs/design/world-and-dust.md` (Gravity Generator) says so.

## Decisions pending (for the owner)
- A natural field (a big asteroid's own gravity, `NaturalFields`) and a ship generator's moving field start no sweep. Default: leave them; held sand near a big asteroid falls when something disturbs it.
- The cap, 4,096 blocks a level, forgets the oldest. Default: keep it; a wall of more sand than that in zero-G near a generator that lights falls only in its newest 4,096 blocks.

## Ideas for the owner
- Save the noted blocks with the chunk (an attachment), so sand held before a restart falls too.
