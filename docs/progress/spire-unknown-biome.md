## Fix: a terraform profile naming a missing biome crashed the server
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. `SpireBlockEntity.finish` looked the profile's biome up with `getHolderOrThrow`: a datapack naming a biome the world lacks (a mod removed, a typo) crashed the server when a pulse ended, and again at every load, since the pulse is saved as running.
- **Fix:** the Spire uses the restored profile only when its biome is in the world (`SpireBlockEntity.knowsBiome`, logged once per biome): a tower says "no profile" and a running pulse stops. `finish` reads the biome with `getHolder` as well.
- **Test:** `SpireGameTests.aProfileWithABiomeTheWorldLacksIsNotUsed`.
