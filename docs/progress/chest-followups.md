## Station chests: the review's follow-ups (2026-11-12)
Two things the reviewer raised on the Station Core's chest (26e252b6).
- `station/OpenSlots`: how many slots of a growing chest are open, worked out at most once a game tick. The Core had this inline; the Station Anchor's chest now has it too. A hopper at a chest whose open slots are full asks about every closed slot every tick, and each ask was three config reads and a ship lookup.
- `debug` readouts (`DebugReadout`): a growing chest reads "items N of M open slots used, 256 in all" in place of "N of 256 slots used", which read as 256 open slots. Any other block's line is unchanged.
- Test: `DebugReadoutGameTests` reads a Station Core's line. The Anchor's and the Core's chest tests pass unchanged.
