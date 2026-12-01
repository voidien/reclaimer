## Build: Create Propulsion's allowed version is capped at [1.1.5,1.2), and a test keeps every mod our required hooks patch capped (2026-12-01)
- **What changed:** answers n1201a-r-propulsion-range ("cap it below the next minor version, [1.1.5,1.2)").
  - `gradle.properties`: `propulsion_version_range` goes from `[1.1.5,)` to `[1.1.5,1.2)`, with a comment on why. Our required hooks (`PropulsionDeadManMixin`, `PropulsionMultiblockDeadManMixin`, `PropulsionThrusterAccessor`) patch its thrusters, so a Propulsion 1.2 that renamed that method or those fields would have crashed the game at start. Now NeoForge shows its wrong-version screen instead. The generated `neoforge.mods.toml` reads `versionRange = "[1.1.5,1.2)"`.
  - New `RequiredMixinBoundsTest` (in `fastTest`) reads the mixin configs `neoforge.mods.toml` lists and keeps the `"required": true` ones (the compat config may miss, so it is left out). It collects every class their mixins name: the `@Mixin` targets and the classes in descriptor strings, since `PropulsionMultiblockDeadManMixin` names Sable's classes in its method descriptor. It maps each package to its mod with a small table in the test and fails, naming the mod and its mixins, when that mod's range has no top. A package the table doesn't know fails too, so a hook on a new mod is looked at once. Today it finds Minecraft (pinned), Create, Sable and Propulsion, all capped.
  - `build.gradle`: the test tasks take `gradle.properties` and the mods.toml template as inputs, so a change to a range alone runs the test again.
- **Docs:** `docs/toolchain.md` gives Propulsion's range; `docs/testing.md` describes the test.
- **Tests:** `RequiredMixinBoundsTest`, 3 tests, pass (the check itself, the range reader on capped and open ranges, the package table).
- **Faults (`tools/fault.py`, unit), 3 of 3 caught, baseline green:**
  - Propulsion back to `[1.1.5,)`: "createpropulsion has no upper version bound (propulsion_version_range=[1.1.5,)) but required mixins patch it: [PropulsionDeadMan...";
  - Sable to `[2.0.6,)`: "sable has no upper version bound (sable_version_range=[2.0.6,)) but required mixins patch it: [LevelPlotMixin, PropulsionDeadMan...";
  - Create to `[6.0.10,)`: "create has no upper version bound (create_version_range=[6.0.10,)) but required mixins patch it: [CreateBlockBreakMixin, Schemat...".
- **Left:** Create Crafts & Additions, TFMG and the two small addons stay open: no required hook patches them (the advanced-electricity hooks are in the optional compat config). The cap assumes Propulsion saves breaking changes for a new minor version, as the page said.
- Also answers n1201a-i-release (the one idea the owner picked there: a check that every mod our required hooks patch has an upper bound).

## Ideas for the owner
- (n1201c-optional-hook-bounds) **Warn about optional hooks on mods with no upper bound:** the same test could log (not fail) an optional compat mixin whose target mod's range has no top, flagging hooks that may quietly stop applying after an update.

## Decisions pending (for the owner)
- None.
