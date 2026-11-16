## 2026-11-16: the Replicator makes Create Offroad's wheel mount and tires
The Omen's rover test (`n1116r`, the owner's answer "Build both now, placing the blocks by id and reading none of their code") found Offroad's part ids from its data files, and the owner left the prices to me. Offroad is bundled with Aeronautics (`docs/toolchain.md`), so its wheels are on every install, and nothing in the Replicator made them.

- **What:** five Replicator recipes, `offroad_wheel_mount`, `offroad_small_tire`, `offroad_tire`, `offroad_large_tire` and `offroad_monstrous_tire`, each making Offroad's own item (`offroad:wheel_mount`, `offroad:small_tire`, `offroad:tire`, `offroad:large_tire`, `offroad:monstrous_tire`; looked up in the registry at datagen, which fails with the id if Offroad's item is gone). **Gate:** Earthfall, as the other Aeronautics parts: a rover is for ruined Earth. **Prices** (placeholders, as the rest of this tier): the mount 40 / 20 / 0 / 10 Metallic, Silicate, Ice and Carbon in 45 s; the tires lean on carbon (they are rubber) and grow with size: small 5 / 3 / 0 / 15, ordinary 10 / 5 / 0 / 30, large 15 / 10 / 0 / 50, monstrous 30 / 15 / 0 / 90.
- **Dust alone:** no components, as the Aeronautics parts: a rover has to be built on Earth, where a Fabricator may not stand yet, and the mount's own Create recipe (casing, spring, iron plates) is open to a player who has the parts.
- **Tests:** `OffroadRecipesTest` (each of the five makes Offroad's own item at Earthfall and takes no items; a bigger tire costs more carbon). `RecipeDescriptionTest` holds each to a description line, written in `ModLangProvider`.
- **Docs:** `docs/progression.md` (the Earthfall row), `docs/design/earth.md`, `docs/design/ships-and-stations.md`; `docs/recipes.md` and `docs/reachability.md` regenerated.

## Known issues
- The rover itself (a mount per wheel on an andesite-casing chassis, motors on the shafts) is the Omen's GameTest and exhibit; there is no recipe for a built rover, only its parts.

## Decisions pending (for the owner)
- **The five prices and the Earthfall gate** are mine, as said: a placeholder set beside the Aeronautics parts. Default: as built. Say a different gate (for example the Starship, so a rover can be built before the portal opens) or other numbers and they change in one place (`ModRecipeProvider.aeronautics`).

## Ideas for the owner
- None.
