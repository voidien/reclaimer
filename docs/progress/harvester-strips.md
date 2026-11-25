## harvester-strips: a use of the Matter Harvester strips a log (2026-11-25)

The owner's note on `n1124f-casing-word` (2026-11-24 evening: "Can we add log stripping to one of our tools or something so we don't need an axe") and the briefing answer of 2026-11-25: "Harvester strips on use".

- **The change.** With the Matter Harvester picked and the hand empty, a plain right-click on a log strips it, with the axe's sound. It goes through the game's tool event for `axe_strip` and then the axe's own table (`BlockState.getToolModifiedState` would ask the empty hand whether it can strip), so every wood strips, and an addon's change or refusal of a strip holds. It costs nothing but the tool's wear. An Andesite Casing then needs no Iron Axe: an Oak Log set down, the Harvester's use, Andesite Alloy used on it.
- **How the click reaches the tool.** A plain click on a block is the block's; a tool got one only with sneak held. `ToolModuleType.takesPlainUse(player, module, pos, state)` is new in the api: a tool that returns true gets the plain click (`ClientNaniteController.toolTakes`). The Harvester says yes for a block that strips. Listed in `docs/design/extension-points.md`.
- The Harvester's tooltip is reworded to fit the new use in 170 characters ("... It grinds ore and rich rock, and a use strips a log."). Its Replicator description has no room for it (170 characters, `DescribedItemTextTest`).
- Test: `AsteroidGameTests.aHarvesterStripsALog` (rock is left alone and not claimed; a log is claimed and stripped; a stripped log is not claimed).

Not seen in a client: looked at in the replay's next sitting, where two casings are owed.

## Ideas for the owner

- (n1125a-casing-word-left) **The Andesite Casing still has no word of ours.** Stripping needs no axe now, but nothing says "set a log down, strip it, use Andesite Alloy on it". Create's own Ponder on the casing shows it; a line on the Codex's "Rock and ore" page would say where to look. Later by default.
