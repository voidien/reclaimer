## Block names: a datapack tag of blocks no rename changes (2026-12-06, rename-guard-tag)
- The Control Panel plan's PR 21 (`cp-plan-final.json`), on the owner's answer `cp-rename-guard` (yes, an empty tag, 2026-12-03); builds on `block-names-api`.
- **What changed:**
  - New block tag `#void_reclaimer:control_panel_no_rename` (`ModBlocks.CONTROL_PANEL_NO_RENAME`), empty by default: for a mod's block that a rename's round trip through its components could harm.
  - `control/BlockNames.refusal(blockEntity)`: "That block keeps its own name" (`message.void_reclaimer.control.no_rename`) for a block in the tag, else null. `BlockNames.rename` returns false for one, changing nothing and firing no `BlockRenameEvent`, so every rename path keeps it: CC `setLabel` gives false, a station's CC `setName` and the Backup Core's screen change nothing. The Control tab's rename (control-rename-payload, PR 22) will show the refusal.
  - Docs: `docs/design/extension-points.md` (the tag's row; `BlockRenameEvent` is not fired for a tagged block).
- **Tests:** `RenameGuardGameTests.aBlockADatapackGuardsKeepsItsNameAndAnotherRenames` (main, X 792_000): the GameTest pack tags the vanilla barrel; a barrel named Grain refuses a rename and the empty name with the refusal and stays Grain; a chest beside it renames.
- **Seen to fail:** `tools/fault.py`, 2 of 2 caught: the refusal check taken out of `rename` (the barrel's rename let through), and `refusal` always null (the barrel's refusal is none).
- Player text: "That block keeps its own name". Not seen in a client: nothing shows it until control-rename-payload (PR 22) gives the Control tab a rename; its look comes with that PR.
- Decided alone: `n1206c-da-rename-guard-words` (the refusal's wording, as the plan has it); `n1206c-da-rename-guard-before-event` (a tagged block is refused before `BlockRenameEvent`, so listeners never see a rename that cannot happen).

## Decisions pending (for the owner)
- None.
