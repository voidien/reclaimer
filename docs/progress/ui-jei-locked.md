## UI 4.6b: JEI hides the Replicator's locked recipes (2026-11-07)
- Plan step 4.6, JEI follows the Replicator, part b of four. The rest of audit finding C10: JEI showed every Replicator recipe, so its list spoiled what the Replicator itself hides as "???".
- **Hidden until unlocked:** `VoidReclaimerJeiPlugin` hides every Replicator recipe whose milestone the player has not reached, as soon as JEI's runtime starts, and checks again once a second on the client tick; a recipe shows again within a second of its milestone. JEI is told only what changed (`compat/jei/LockedRecipes`, which holds no JEI types, so it is unit tested). A new runtime (joining a world, a recipe reload) starts with nothing hidden, so the set is cleared with it.
- **The Codex's Recipes button** hides while JEI shows no recipe for its item, which is when its only recipes are locked Replicator ones (`RecipeViewer.hasRecipes`, JEI's category and recipe lookups with the item as output; hidden recipes don't count).
- Only the Replicator's recipes are gated: machine and Fabricator recipes have no milestone and stay visible.
- Tests: `LockedRecipesTest` (3): each locked recipe is hidden once, an unlocked one comes back, a recipe that is gone comes back, and `clear` starts over. Faults caught: telling JEI to hide a recipe again on every check, and never showing a hidden recipe again.
- In the client (vrtest): with Structural Lattice (`dyson_tier_3`) revoked, R over a Core Mk IV opened nothing; two seconds after granting it back, R showed its Replicator recipe. With The Starship revoked, the Codex's Ruined Earth page showed Ponder only; after the grant, Ponder and Recipes. Flight's Recipes button still shows.
- **In-game checklist:** on a fresh body, look up a late item (say the Mechanical Drill) in JEI: no Replicator recipe. `/void_reclaimer milestone grant @s <its milestone>`: within a second its recipe is back. The Codex's Recipes button on a page whose item is still locked is hidden.

## Decisions pending (for the owner)
- **Locked recipes are hidden, not shown greyed or as "???"** (the plan's wording, approved). Creative mode hides them too, as the Replicator does: unlocks are per body, not per game mode. `/void_reclaimer milestone grant` shows them.
- **Checked once a second** (made without the owner): a milestone reached shows its recipes in JEI within a second, with no new packet or event.
