## Asteroids: hollow giants, a crystal geode or an ice cave entered through a crack (2026-12-08, hollow-giants)

- The ambience plan's `hollow-giants` (IDEA-007, the owner's answer n1207d-hollow and the note "Make 3-4 different types"; this PR builds the crystal geode and the ice cave). Stacked on asteroid-crystals, whose clusters line the walls.
- `asteroid/AsteroidHollows` (config-free): a share of the giants are hollow, drawn from the body's seed; the cavern's direction from the middle, spread evenly over the sphere; whether a block is carved (inside the cavern, or within 3 blocks of the line out through it, past its middle); an ice giant's is an ice cave, any other's a geode.
- `AsteroidChunkGenerator.fillAsteroids` leaves a hollow giant's carved cells open, and grows clusters of the giant's kind on its cavern's walls (0.35 of the wall cells in a geode, 0.06 in an ice cave, through `AsteroidCrystals`, the rock being the giant less its carved cells). New config `asteroids.hollowShare` (0.25). Giants already generated keep what they have. The extra cost is one test of a carved cell for each block of a hollow giant only.
- Tests: `AsteroidHollowsTest` (unit): only giants are hollow; a quarter of 4,000 giants at 0.25, none at 0; the same seed the same hollow, an ice giant's a cave with fewer clusters, a unit direction; the cavern and the crack carved, the middle not, the crack's mouth 2.5 blocks off its line carved and 4 off not, the far side not, the cavern inside the inner limit. `AsteroidGameTests.aHollowGiantHasItsCavernAndCrack` (generated chunks at a share of 1: the cavern's middle and the crack open, 3 or more clusters on its walls, the middle rock; at 0 the same places rock; batch `crystal_share_config`, which now puts the hollow share back too).
- Seen to fail: 8/8. Unit 6/6; GameTest 2/2 in `AsteroidChunkGenerator` (the carve skipped, caught as "the cavern's middle holds asteroid_silicate"; the wall share at 0, caught as "grew 1 clusters on its walls").
- Docs: `docs/design/machines-and-materials.md` ("Hollow asteroids and crystals"), the config comment.
- Not seen in a client: a geode and an ice cave, for the stretch's batch client check after the merge (find a giant far out in new chunks).
- Known issues: none. Not measured yet against the 65 ms giant column (plan): to do in the batch check.

## Decisions pending (for the owner)

- (n1208k-hollow-share) Numbers and config: a quarter of new giants hollow, `asteroids.hollowShare` (0.25). Default: these.
- (n1208k-hollow-shape) Numbers: the cavern 0.3 of the giant's half-widths across (30 to 45 blocks), 0.35 of the way out; the crack 6 blocks wide. Default: these.
- (n1208k-hollow-crystals) Numbers: clusters on 0.35 of a geode's wall cells and 0.06 of an ice cave's. Default: these.
- (n1208k-ice-cave-cache) Gameplay: the ice cave's frozen-in cache (a locker in the ice) waits for a later PR, as a generated chunk can't fill a locker's loot here. Default: a later PR.
