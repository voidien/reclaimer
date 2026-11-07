## UI 4.2g: the Codex's Recipes and Uses buttons (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Recipes shows how it's made": "Both, as two buttons").
- Under a Systems page, a **Uses** button now sits beside Recipes: it opens JEI on what the page's `recipes` item is used in, as JEI's U key does. Ponder, Recipes and Uses share the row's left, a third each, before Collect output. Each still keeps its place and shows only when it has something to open: Uses only while JEI shows a recipe that uses the item, so a locked Replicator recipe doesn't count (`RecipeViewer.hasUses`, from the JEI plugin's input focus).
- `RecipeViewer.set` takes the uses viewer and its check beside the recipes ones; the JEI plugin fills all four and clears them when its runtime stops. The `recipes` field of a Codex page is unchanged and now drives both buttons (`docs/design/extension-points.md`).
- No unit test: the buttons only pass JEI's own lookups through; checked in the client.
- **In-game checklist:** on the Machines page, Ponder, Recipes and Uses sit at the left of the row and Collect output at the right. Uses opens JEI on the item's uses, and Esc comes back to the Codex. On a page whose item nothing uses yet, Uses is hidden.

## Known issues
- JEI's uses of a block open on its "Block Tags" category first (the Machines page's item lists `minecraft:mineable/pickaxe` before its machine recipes), as JEI's own U key does; JEI picks the order.

## Decisions pending (for the owner)
- **One link for both buttons** (made without the owner): Uses shows the uses of the same `recipes` item, so a page needs no new field.
