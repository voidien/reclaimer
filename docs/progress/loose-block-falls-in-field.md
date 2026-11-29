## loose-block-falls-in-field: a block let loose and put back in zero-G falls when a field lights over it (2026-11-28)

The known-issues sweep (the owner, 2026-11-28: worst for a player first, one branch per issue), the rest of L17. Since `zero-g-falling-entity` a falling block entity let loose in zero-G by anything but a `FallingBlock`'s own tick (scaffolding with nothing to stand on, Create's Potato Cannon) is put back as its block, with the tick its placing scheduled cleared so it does not come loose again at once. A Gravity Generator lit over it afterwards then did nothing: unsupported scaffolding hung in the field until something next changed beside it.

- **`HeldFalling.holdLoose` (new).** A block put back that is no `FallingBlock` is noted with the block it is (`Held.loose`, by place, at most `MOST` kept as the held blocks are).
- **`HeldFalling.sweep`.** A loose block still in its place whose spot is no longer zero-G gets its tick back (`DELAY`, 2) and is forgotten, so the block decides for itself again: unsupported scaffolding falls, supported scaffolding and a Potato Cannon's stone stay. One whose place holds another block now is forgotten. A tick, not `FallingBlockEntity.fall`, which would drop supported scaffolding too and lose a block entity's data. A generator's change sweeps when either list has something in it.
- `HeldFalling.holds` answers for a loose block too (only the GameTests ask it).
- Known issues: L17 is narrowed to one loaded from disk, one whose spot is taken, and the note kept in memory only.
- **Test.** `GravityGameTests.aLooseScaffoldingFallsWhenAGeneratorLightsUnderIt` (batch `gravity_holding_off`, at 294_200 80 0): scaffolding placed in deep space with nothing under it is put back and noted; a plane generator lit under it, the scaffolding falls three blocks onto the floor and is no longer noted.

Faults caught: 2 of 2, after green baselines (the new test and `aBlockLetLooseByAnyMeansStaysInZeroG`). The put-back block not noted: "the scaffolding put back was not noted". The sweep giving no tick back: "the scaffolding did not fall once the field lit: Block{minecraft:air} on the floor, Block{minecraft:scaffolding} where it was".

Not seen in a client: no text changed; the fall is read in the GameTest.

## Decisions pending (for the owner)
- None.
