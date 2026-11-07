## UI 4.2c: the Codex's Ponder and Recipes buttons (2026-11-07)
- Plan step 4.2, the Codex, part c of three, which finishes 4.2.
- **Under the chosen Systems page,** two buttons share the button row beneath the page's box:
  - **Ponder** opens the page's `ponder` item's scenes, when Ponder has scenes for it (`PonderIndex.getSceneAccess().doScenesExistForId`). Ponder's back arrow or Backspace comes back to the Codex; Esc closes everything, as it does wherever Ponder opens.
  - **Recipes** shows how the page's `recipes` item is made, in JEI's recipe screen (an output focus); Esc comes back.
  - Each shows only when the page has its link; Recipes only while JEI runs. The two keep their places, so Recipes stays on the right when a page has no Ponder link.
- **`client/screen/RecipeViewer`:** screens open recipes only through this, so they load without JEI. `VoidReclaimerJeiPlugin` fills it in `onRuntimeAvailable` and clears it in `onRuntimeUnavailable`. 4.6 (JEI follows the Replicator) will use it too.
- The Replicator screen now sets which buttons show at the end of `init`, not a tick later. Before, every button flashed up for the first frame on opening.
- Tests: `CodexEntryTest.theBuiltInPagesAreWhole` now also checks that each built-in page's Ponder link has a scene registered in `VoidReclaimerPonderPlugin`, by block id. Fault caught: Backup Cores' page pointing at the Dust Sensor, which has no scene.
- In the client (vrtest): Flight shows Recipes only, Backup Cores shows both. Ponder opened "Coming Back with a Backup Core" and Backspace came back to the same page. Recipes opened the Backup Core's Replicator recipe in JEI and Esc came back. After a close and reopen, the Codex was still on Systems with Backup Cores chosen. `gui` found no overlaps.
- **In-game checklist:** R, Codex, Systems. Flight: Recipes shows, Ponder doesn't. Backup Cores: both. Ponder: the scene plays, and Backspace comes back. Recipes: JEI shows the Backup Core's recipe, and Esc comes back.

## Decisions pending (for the owner)
- **Labels "Ponder" and "Recipes"** (made without the owner): Create's own word for its scenes, and JEI's for its screen; not in the AI's voice, as buttons are plain.
- **Hidden, not greyed** (made without the owner): a page with no link, or no JEI, shows no button at all. The two keep fixed places.
- **Recipes opens how the item is made, not its uses** (made without the owner).
- **Esc from Ponder closes everything** (Ponder's own behaviour, kept): its back arrow and Backspace return to the Codex.
