## Held bodies: a held spider climbs walls in its frame, by a new tag (2026-11-30)
- **What changed:** known issue L38, from the owner's work list for the 11-30 stretch ("a climbable-walls tag"). A held mob climbs a ladder in its frame since `held-mob-climbs`, but a held spider stood at a wall: `Holds.climbing` asked only for a ladder at the feet, where vanilla's spider climbs any wall its last move ran into. Now a living thing in the new entity type tag `#void_reclaimer:held_wall_climbers` (spiders and cave spiders by default) climbs whatever wall its last move ran into across its frame's up, with the ladder's numbers: its speed going in capped, its fall forgotten, and 0.2 up after a move into the wall.
- **Extension point:** `#void_reclaimer:held_wall_climbers` (entity type tag), in `docs/design/extension-points.md`; the GameTest pack adds sheep.
- **Tests:** GameTest `HeldPlayerGameTests.aHeldWallClimberClimbsABareWallInItsFrame`: on a deck turned on its side, a spider, a sheep (the GameTest pack's) and a pig walk into a bare wall: the spider and the sheep are over 1.5 blocks up it after 30 ticks, the pig stays on the floor.
- **Faults: 2 of 2 caught.** No wall climb: "the spider did not climb the wall" (spider, sheep and pig all at 0 up at tick 29). The climb asked of spiders by class, not the tag: "the sheep the GameTest pack adds to #void_reclaimer:held_wall_climbers did not climb the wall".
- Known issue L38 narrowed: no climb sound or pose plays for a held body. `docs/design/ships-and-stations.md` (the held ladder climb) says so.

Not seen in a client: no text changed; the climb is read in the GameTest.

## Decisions pending (for the owner)
- **The kind of tag for L38's wall climb** (row `n1130w-held-climb-tag`): an entity type tag of the mobs that climb any wall while held (spiders and cave spiders), so a pack's own spiders join it. The other way, a block tag of walls a held spider climbs, would need every solid block in it to match vanilla, where a spider climbs any wall.
