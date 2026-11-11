## Gravity Generator: a box field costs by its volume (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (box-cost: by volume, a tall box costs more). `GravityField.fePerTickBox` now takes the height: the volume to the power two thirds, over four, stands where a sphere's radius squared does. A cube as wide as a sphere costs what the sphere does; any box costs what the cube of its volume does.

- With the default numbers (0.1 FE per radius squared): 8 x 8 x 8 costs 1.6 over the base, 8 x 16 x 8 costs 2.5 (was 1.6), 16 x 4 x 16 costs 2.5 (was 6.4), 32 cubed 25.6 as before.
- Files: `space/GravityField.java`, `station/GravityGeneratorBlockEntity.java`, `GravityFieldTest.aBoxCostsByItsVolume`, `GravityGameTests.aBoxFieldPullsOnlyInsideItsBox`, `docs/design/world-and-dust.md`.

## Decisions pending (for the owner)
- **The volume formula is mine.** "By volume" was the answer; the two-thirds power keeps a cube level with the sphere of its width, and makes a wide, low deck cheaper than it was (16 x 4 x 16: 2.5 FE a tick over the base, was 6.4). The plain alternative is cost straight by volume, which makes big rooms far dearer than spheres. Default: the two-thirds power.
