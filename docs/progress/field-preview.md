## Gravity Generator: the field preview (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (box-cost) and at the briefing: a toggle for a 3D preview of the field, not in the GUI but as phantom blocks in the world, the way the Monolith's ghost print shows.

- **"Show field" / "Hide field"** on the generator's screen, right of the FE line. Shown, the field's skin stands in the world as small translucent blocks: violet where it pulls, amber where it pushes. It follows every change of the settings, and aboard a ship it turns with the ship.
- **What is drawn** (`client/render/FieldPreview`, pure): the cells whose middle is in the field with a neighbour that is not, by the same rules the field pulls by (`FieldPreviewTest.insideIsWhereTheFieldPulls` holds the two together). Over about 3,000 cells the skin is thinned to a cage of lines, doubling the spacing until it fits; a box keeps its twelve edges whole. A field wider than 129 blocks (a raised `gravityMaxRadius`) is sampled every few blocks.
- **Client-only** (`GravityPreviewRenderer`, a block entity renderer): which generators show is this client's own set, nothing saved or sent, off after a restart. No server, save or network change.
- Files: `client/render/FieldPreview.java` (new), `GravityPreviewRenderer.java` (new), `client/screen/GravityGeneratorScreen.java`, `VoidReclaimerClient.java`, `datagen/ModLangProvider.java` and the generated lang, `FieldPreviewTest` (new), `docs/design/world-and-dust.md`.
- **Seen in the client:** a violet half sphere over a floor generator, an amber box of 20 x 6 x 12 at -50%, and a 64-block sphere as a cage of lines from 100 blocks off; the button fits beside the FE line.
- **One fault caught:** `inside` for a box without its floor check fails `insideIsWhereTheFieldPulls` and `aSmallFieldShowsItsWholeSkinAndNothingInside`.
- **In-game check:** place a Gravity Generator, open its screen, press "Show field": a violet half sphere over its face; swap to Box and step the sides, and the cage follows; take the strength under 0 and it turns amber; "Hide field" takes it away.

### Decisions pending (for the owner)
- **The preview is forgotten on a restart, and is yours alone.** It is a client-side toggle for each generator. Default: keep. Saving it on the block (so a computer could switch it, and it survives a restart) would be a small server change: say if you want it.
- **The preview shows the skin as small blocks on a cage of lines**, not every block of the volume: a 64-block sphere is over 70,000 skin cells. Default: keep; the look (size of the blocks, colours, how dense) is easy to change.
