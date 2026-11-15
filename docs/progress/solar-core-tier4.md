## The Solar Core Mk IV pays the Titan shell's second core (solar-core-tier4, 2026-11-14)

The owner's answer on the CC track's list ("Solar Core Mk IV goes into `tier4_cores`", `docs/approved-ideas.md`, n1113v) is built. `#void_reclaimer:tier4_cores`, the item tag of cores that pay a Titan shell's second core, held only the Core Mk IV; `ModItemTagsProvider` now adds the Solar Core Mk IV, so either one, or any core a pack adds, pays it. The recipe is unchanged (it takes the tag), so the recipe docs and the JEI category read the same; JEI cycles both cores in that slot. The Titan still unfolds with a Core Mk IV on each core mount, whatever paid: the Solar Core Mk IV (a tier 4 core, `ModuleStats.core(4, ...)`) is only a way to pay for one.

- **Tests:** `RemoteShellGameTests.aSolarCoreMk4PaysTheTitanShellsSecondCore` (a Solar Core Mk III does not pay the shell's second core, a Solar Core Mk IV does: queued). The clock test of the same extension point shares its setup now (`playerWithTheTitanSections`).
- **Docs:** `docs/design/extension-points.md` (the `tier4_cores` row), the tag's own comment in `ModTags`.

## Decisions pending (for the owner)

- None.
