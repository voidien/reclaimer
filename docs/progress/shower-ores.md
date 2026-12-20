## Discovery: shower-ores, a rock shower brings only the early ores (2026-12-20, shower-ores)

- The owner's answer on the Running page row `n1219d-q-shower-ore` (2026-12-20): "A tag of its own, early ores only". A new block tag `#void_reclaimer:shower_ores` (datagen, `ModBlocks.SHOWER_ORES`) holds iron, copper, coal and quartz ore, and the rock shower's `ores` defaults to it (`rock_shower.json`, its GameTest pack copy, `RockShowerDiscovery.DEFAULTS`); before, a shower's rock took one ore from all of `#void_reclaimer:asteroid_ores`, so it could bring platinum or gold early. `docs/design/extension-points.md` lists the tag and the new default.
- "Early" is read as: the asteroid ores whose vein comes in rocks of any size and at no depth (`BuiltinVeins`, smallest rock 0), the ones a Drone finds in its first rocks. Zinc, lead, lithium, redstone (large rocks), nickel, platinum (big), gold (huge) and Void Alloy (deep) are left out. A pack adds its early ore to the tag.
- Tests: `RockShowerTest.aShowersOresAreTheEarlyOnesFoundInRocksOfAnySize` (every shower ore is an asteroid ore whose vein comes in rocks of any size, and every such ore is in the tag; it reads the generated tags); `RockShowerTest`'s empty-file test names the new default. `tools/fault.py`: 3 of 3 caught (platinum added to the tag; coal dropped from it; the code's default back at `asteroid_ores`). No new GameTest: `RockShowerGameTests` already checks a shower's ore comes from its entry's tag, and the tag is data.
- Not seen in a client: a shower's rocks (the tag only changes which ore a rock carries).
- Known issues: none.

## Decisions pending (for the owner)

- (n1220b-q-shower-early-ores) **Which ores are "early" for a rock shower:** built as iron, copper, coal and quartz, the asteroid ores that come in rocks of any size; zinc (needed for brass) is in large rocks only, so it is left out. Which ores is balance, so it is a question on the Running page; built this way until you say.
