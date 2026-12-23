## 2026-12-22: the Carved Block, a block made of up to 128 pieces of other blocks (`carved-block`)
- A block cut into flat pieces, 128 to a full one, each a quarter wide and high and an eighth thick, of any blocks together (the owner's answers of 2026-12-22: "128 flat pieces", several blocks in one). The tool that cuts it comes in the next change; until then a command or a schematic places one.
- It looks like its pieces: a cut plate keeps its rivets where they were, glass lets you see through, and a glowing piece shines.
- It weighs and holds as a Hull Plate whatever it is made of (row n1222k-shape-weight). You bump into it by half cubes; your aim finds the single pieces.
- Broken, it comes back as an item with its pieces and shows them in the hand. A sneaking wrench picks it up, a plain one turns it. A piece of a mod that is gone is kept and shows as plain steel until the mod is back.
- A schematic turns and mirrors the pieces with the block and asks for one block of each kind.
- A crash's ghost of one keeps its pieces and asks for the blocks they are made of, so a repair puts the same thing back and is paid for it (new block tag `#void_reclaimer:ghost_keeps_data`: a pack's block whose data is what it is made of, and never what it holds, may join it).
- For computers: `carved_block` peripheral, `getPieces()` counts its pieces by block.
- Tests: `CarvingTest`, `CarvedFacesTest`, `CarvedBlockGameTests` (its item, its light, a gone mod's pieces, a bearing's turn, a schematic's turn), `BayCopyGameTests` and `HelperRepairGameTests` with a broken one, and one in `RemovalPathsGameTests`. 25 planted faults, all caught.
- The review (saved data, rule 9) found that a carved block broken in a crash was filled again for nothing; fixed here as above.
- Client look: carvings of one and two materials beside each other, glass and glowing ones among them, each piece with its block's own face.
- Known issues: a carving that can't be read at all, which only a damaged save has, is lost when its block is broken.

Decisions pending (for the owner):
- n1222k-shape-weight: what a shaped plate and a carved block weigh. Default: a whole plate, whatever is cut away, as Create weighs stairs. I recommend by how much metal is left.
