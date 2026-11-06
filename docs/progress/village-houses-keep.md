## Fix: villagers build round what a player puts down
- The full mod review (2026-11-06) found that a Monolith's houses were set over whatever stood there (`VillageBuilder`, any block that wasn't the house's own), and only other houses kept a site taken: a player's chests, machines or a Shield pylon's stone in a house's way were replaced, and since a house that has lost a block goes back to being built, again every time.
- Villagers now set a block only where the spot is empty (replaceable) or holds Earth's own ground, the new block tag `#void_reclaimer:village_clears` (`#minecraft:dirt`, `#minecraft:base_stone_overworld`, `#minecraft:sand`, gravel, Ashen Slag), and never over a block entity (`VillageBuilder.clears`).
- A new house goes only to a site where every block it sets may go (`roomFor`); otherwise the next site. A block a player puts in a standing house isn't damage (`damaged` counts only spots villagers could set again), and a house being mended builds round it.
- Tests: `MonolithGameTests.villagersBuildRoundWhatAPlayerPutDown` (a chest where the first house's floor would go, one put into a finished house's wall, and a real hole beside it that is mended) and `aDatapackSaysWhatVillagersDig` (the GameTest pack adds hay bales to the tag). Fault checks: a new house going anywhere, a player's block counted as damage, mending over anything, and the tag not read each fail them. All 21 Monolith GameTests pass.

## Decisions pending (for the owner)
- **What villagers may dig away** (default: the tag above, Earth's natural ground). A player's dirt or stone counts as ground and is dug away. Say if they should dig nothing at all (a house on a slope would then wait for a flatter site).

## Ideas for the owner
- **`debug village`**: a Monolith's houses, each one's site, how far built, and which cells it is building round, so a stuck or odd house can be read without the screen.
