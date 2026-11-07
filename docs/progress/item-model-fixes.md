## Three items had no model (2026-11-06)
Found while checking UI 1.5b: the Replicator's Parts list showed the Filter Cartridge as purple and black checks.
- **Item models:** the Filter Cartridge, the Ion Shield Upgrade and the Shield Cell had textures but no item model, so they showed the missing-model checks everywhere (inventory, Replicator, JEI). `ModItemModelProvider` now makes a plain one for each.
- **Two stray textures:** `textures/block/asteroid_platinum #b8d4e8_ore.png` and `asteroid_quartz #f2eee6_ore.png`, left over from making the ore textures (1df3b137), are gone. Their names are not valid resource paths, so the game only logged "Invalid path in pack" for them and never used them; the real `asteroid_platinum_ore.png` and `asteroid_quartz_ore.png` stay.
- **`AssetFilesTest`** (unit, no game): every item texture has an item model, and every file under our assets has a name the game can load.

**Test checklist:** in the game, the three items show their pictures in the inventory and in the Replicator's lists (Parts holds the Filter Cartridge). The client log has no "Unable to load model: 'void_reclaimer:item/" and no "Invalid path in pack: void_reclaimer:" lines.
