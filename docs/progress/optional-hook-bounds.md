## Tests: optional compat hooks on mods with no upper bound are logged (2026-12-10, `optional-hook-bounds`)
- `RequiredMixinBoundsTest.optionalHooksOnModsWithNoUpperBoundAreLogged`: reads the compat mixin config (`"required": false`) as the required check reads its own, and logs (never fails) each mod with an open range that an optional hook patches, and any hook class the package table does not know. Printed under the test, and kept in `build/optional-mixin-bounds.txt`. It fails only when it finds no optional mixins or one listed in both configs. Today it logs one line: the advanced electricity addon (`light_bulb_addon_create_crafts_and__addions`, `[1.21.1_1.0.0,)`) is patched by all five optional hooks (`CogScriptHoloMixin`, `StormInSpaceMixin`, `StormSoundInSpaceMixin`, `WindInSpaceMixin`, `WindTurbineSaysNoWindMixin`).
- `openRangeLinesNameOnlyTheModsWithNoTop` (unit): a capped mod gets no line, an open one and one with no range each get theirs. `docs/testing.md` says so.
- Fault check (`tools/light.sh tools/fault.py`, unit only), 2 of 2 caught: the open-range check never true (caught by `openRangeLinesNameOnlyTheModsWithNoTop`); the config read swapped (caught by the required check's own count, "found only 5 required mixins").
- Closes: n1201c-optional-hook-bounds
- Not seen in a client: a unit test's log.

## Decisions pending (for the owner)
- (Decided alone: tests.) The log goes to the test's output and to `build/optional-mixin-bounds.txt` (Gradle hides a passing test's output), rather than failing or warning in the build.
