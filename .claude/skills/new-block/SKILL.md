---
name: new-block
description: Add a block or block item to Void Reclaimer with all its registration, datagen, recipe, lang, CC peripheral, far screen, docs and tests. Use whenever a new block is added.
---

Every step below is a file a real block needed (see the Docking Clamp, commit 46791da). Follow the block nearest yours and match it. Skip a step only when it truly does not apply, and say so in the PR.

**Code**
1. The block and block entity classes in their feature package (`station/`, `machine/`, `ship/`). Pure logic goes in a config-free class with a unit test.
2. `registry/ModBlocks.java`, `ModItems.java` (a `BlockItem`), `ModBlockEntities.java`, `ModCreativeTabs.java`.

**Datagen**, in `datagen/`
3. `ModBlockStateProvider`: the blockstate, model and item model.
4. `ModBlockLootProvider`: `dropSelf` or its own table.
5. `ModBlockTagsProvider`: `mineable/pickaxe` at least. Open sets are tags, not code (`CLAUDE.md` "Extensibility").
6. `ModRecipeProvider`: a Replicator recipe, with a milestone and a placeholder price noted in the progress file.
7. `ModLangProvider`: the name, every message, and a line in `addReplicatorDescriptions` (`RecipeDescriptionTest` fails without it).
8. Run `./gradlew runData` and commit `src/generated`.
   A block with no recipe, Replicator row or loot table (a fluid's block, one that only appears) needs a line in `docs/wiki/sources.txt` saying how a
   player gets it; `python3 tools/test_mod_wiki.py` checks it in seconds, `tools/verify.sh` only at the end of a ship.

**Art:** placeholder textures are allowed: add them to `docs/art/ASSETS.md` with `python3 tools/art/asset_list.py`.

**A screen** (follow `FabricatorMenu`): the block entity writes its own position in `writeClientSideData` and returns no menu for a spectator (a spectator's right-click skips the block's own code and sends no extra data, which crashes the client); the server menu keeps the block entity and `stillValid` checks it is that very one, in reach by `player.canInteractWithBlock`, which Sable patches for blocks on a ship (a plot's coordinates are millions of blocks off). `StationGameTests.ourScreensStayOpenAboardAStation` finds every screen aboard by itself.

**A far screen** (any block with a screen; the owner's idea n1117k-new-block-far): decide whether a player may open it from afar over the network, as our seven machines with screens can, and say which in the progress note. If yes: the block goes in `#void_reclaimer:far_screens` (`ModBlockTagsProvider`), its block entity is an `api.link.FarScreenHost` (`farRefusal()` says why it can't open now, as a right-click would, or null) and its menu an `api.link.FarScreenMenu`: the server constructor keeps `FarScreenMenu.opening(player)`, `writeClientSideData` calls `FarScreenMenu.write(menu, buffer)` after the position, the client constructor keeps `FarScreenMenu.read(buffer)`, and `stillValid` asks `far()` when it is not null. From afar the menu is controls only (no body slots, no slot click, no shift-click) and finds its block through itself, never `player.level()`. A GameTest opens it from afar (`FarScreensGameTests`). The contract in full: `docs/design/extension-points.md`, the `api.link.FarScreenHost` row.

**Reach** (any server check that the player is near the block, not only a menu's): `player.canInteractWithBlock(pos, extra)`. Sable corrects `Entity.distanceToSqr(Vec3)` for a block on a ship, but not `Vec3.distanceTo` or `player.position()` against `pos.getCenter()`: those measure to the plot, millions of blocks off (a fault check found it, 2026-11-06).

**Saved data:** never save under "id", "x", "y", "z", "components" or NeoForge's keys: a chunk's save writes them over a block entity's own data, so an id saved as "id" was a new one at every load (`ReservedTagKeysTest`). Name a key after what it is (`core_id`, `station_id`).

**Items:** a block that drops its items when broken is `Clearable`, or a Sable ship lifting it doubles them; add it to `StationGameTests.HOLDERS`. A Create machine of ours does both through `machine/HoldsItems`.

**CC: Tweaked** (standing rule): a block with state or actions gets a peripheral in the same PR: its functions in `compat/functions/<Name>Functions.java` (public final, the block entity first, nothing of CC's but `@LuaFunction`, so other computer mods can call them; `SharedFunctionsTest`), and `compat/cc/<Name>Peripheral.java`, which extends it and is registered in `CCCompat.Sources.all()`, rows in `docs/CC_PERIPHERALS.md` (every `@LuaFunction` by name, or `CCPeripheralsListedTest` fails), a test in `CCPeripheralGameTests`. A block entity with nothing a computer should read or set gets a line with the reason under "Blocks with no peripheral" in `docs/CC_PERIPHERALS.md` instead (`EveryBlockEntityHasAPeripheralOrAReasonTest` fails for one with neither).

**Tests:** a GameTest for the behaviour, on a chunk the test holds a ticket on, mutation-checked: break the feature, see the test fail, restore.

**Docs:** `docs/progress/<slug>.md` for this PR; `CLAUDE.md` only for a new settled decision or extension point; a config number goes in `Config.java` with a comment.

**Before the push:** `tools/verify.sh`.
