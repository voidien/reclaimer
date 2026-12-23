## 2026-12-22: the Plate Carver cuts blocks into pieces and builds with them (`plate-carver`)
- A new tool, from the Fabricator (Expansion): click a full block to cut pieces out of it, 128 to a block; sneak and click to fill pieces in, of the block in your other hand or of the last one it used. Several blocks can share one place (the owner's answers of 2026-12-22: 128 flat pieces, several blocks in one, cut pieces come back).
- Hold the shape wheel's key with it in hand to pick how much a click cuts: one piece, a small cube, a half cube, a row across, a row up and down, or a whole layer an eighth thick. An outline shows what the click would change, amber to cut and cyan to fill.
- The cut pieces stay in the tool, listed on its tooltip. 128 of one block come back as that block; a fill that is short takes one plain block from you, never a named one. In creative it costs nothing.
- It does not cut machines, blocks that are not whole, worn plates, rock that needs a drill, ores, or what needs a diamond pickaxe. A pack changes that with `#void_reclaimer:plate_carver/refused`, and an addon can refuse any cut or fill (`CarveEvent`).
- Two iron ingots, two andesite alloy and a little dust (row n1222k-carver-price).
- Placeholder art: the tool's icon, made in code (`tools/art/plates/make_plates.py`).
- Tests: `CarveBrushTest` (each brush falls a block into even parts; the pieces are saved), `PlateCarverGameTests` (cut and filled on all six sides, a thousand random clicks that lose and make no piece, what it refuses, what a fill costs, in flight and in creative).
- 28 planted faults, all caught. The last one needed a new case: a cut past the world's border.
- The review (saved data, rule 9) found these, fixed here: a relic prop could be cut and rebuilt whole; an addon that broke the block as it was cut could give its pieces twice; leaves and wet blocks gave pieces that were not plain; the wheel opened for a carver that was not the one in use.
- Client look: the wheel, each brush shown as the pieces it takes out. The tool was not used by hand in the client: what it cuts is tested on the server.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-carver-price: what the Plate Carver costs. Default: two iron ingots, two andesite alloy, 8 silicate, 4 metallic and 2 volatile dust in the Fabricator, from Expansion.
- n1222k-carver-hands: how it is used. Default: a click cuts, a sneaking click fills; the pieces stay in the tool and are no items of their own.
- n1222k-carver-cuts: what it may cut. Default: any whole plain block, but not worn plates, rock for a drill, ores, or what needs a diamond pickaxe.
