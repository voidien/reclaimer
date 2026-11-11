## Mag Boots: the wider magnetic tag (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (boots-magnetic). `#void_reclaimer:magnetic` now also has: the storage blocks of copper, gold, brass and zinc (and aluminum and lead, by the same "every metal storage block"); our Viewport, Viewport Pane, Hull Door, Hull Lamp and Light Strip; and Create's machines.

- **Our own materials, checked as asked:** every `hull/` recipe result not already in the tag was read. All five have hull plating in the recipe, directly or through the Viewport or the lamp, so all five went in. Nothing of ours with glass in it is left out.
- **Create's machines** have no tag of their own, so datagen lists every Create block a wrench turns (`IWrenchable`), one by one, about 190 optional entries, less the cloth and wood ones (sails, belts, water wheels, windmill parts, table cloths, copycats). A datapack can take any out. A later Create's new blocks are not in until the data is generated again.
- Files: `datagen/ModBlockTagsProvider.java`, the generated `tags/block/magnetic.json`, `MagBootsGameTests.bootsHoldToMagneticBlocksAndLetGoByTheRules` (one fault caught, in the generated JSON), `docs/design/extension-points.md`.

## Decisions pending (for the owner)
- **Create's machines as magnetic: the list is wide.** It has shafts, cogwheels, presses, tanks and pipes, and also small things a wrench turns: nixie tubes, postboxes, valve handles, ladders, scaffolding, doors, train tracks. Default: all in. Name any kinds to take out.
- **Aluminum and lead storage blocks** went in with the four you named. Default: in.
