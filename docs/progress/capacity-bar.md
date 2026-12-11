## UI: the capacity bar in the experience bar's slot (2026-12-11, capacity-bar)

- UI redo, the audit's step 16 (the owner's answer `n1211l-q-capacity-bar`, "Build it as the audit says, red from 90%"): `client/hud/CapacityBarLayer` replaces vanilla's `minecraft:experience_bar` layer with SE's capacity bar: as wide as the hotbar and 5 px tall where the experience bar was, a dark back and a 3 px fill showing the share of the body's open main-inventory slots that hold something (open as `InventoryLock.isLocked` has them: the hotbar and the rows the body's parts open, a flown drone's one slot, all 36 in creative), cyan, red (`Kit.CRITICAL`) from 90%. It shows where vanilla's bar would: a game mode with experience, not riding something that jumps.
- `CapacityBar` (pure): the lit width (none when empty, all only when full, at least a pixel for one slot) and the red rule.
- HUD Settings lists it by vanilla's slot, "Capacity bar" (`HudPieces.VANILLA_SLOTS`), after the energy cells; `hud.hiddenLayers`'s comment names it.
- Docs: `docs/design/ui.md` (the capacity bar bullet).
- Tests: `CapacityBarTest` (new, 2), `HudPiecesTest` (the vanilla slots).
- Seen to fail: `tools/fault.py`, 3 of 3 caught: red only past 90% (90% exactly failed), full lit one short, one slot in 1000 unlit.
- Client look: in the test client at GUI 2, survival: with 3 stacks a short cyan fill under the hotbar over the full-width dark back, the health and energy rows clear above it; with every open slot full, the whole bar red.
- Known issues: none new. Vanilla's experience level number still draws over the bar when the player has levels.
- Ref: `capacity-bar`.

## Decisions pending (for the owner)
- n1211w-da-capacity-bar-look: the capacity bar is a dark 182 x 5 back with a 3 px cyan fill, red from 90%; a slot counts as used when it holds anything, whatever the stack's size. (Decided alone: screen layout; the rule is the audit's "slots used / total".)
- n1211w-da-capacity-bar-level: vanilla's experience level number still draws over the bar when the player has levels, rather than being hidden with the bar. (Decided alone: the safer choice, nothing a player had is lost.)
