## UI: the fall alert gets the centre notification slot (2026-12-11, falling-slot)

- UI redo, the audit's centre one-offs (the owner's answer `n1211z-q-falling-slot`, "Build it with the id void_reclaimer:falling"): the walking Mech's red "FALLING: SPACE FOR THRUSTERS" leaves the flight layer's fixed place 62 px over the bottom for a layer of its own, `void_reclaimer:falling` (`client/hud/FallingLayer`), registered above vanilla's air layer so the health, energy and air rows have set `Gui.leftHeight` and `rightHeight` first. It stands centred over vanilla's action bar line, its plate a pixel clear of the action bar's backdrop (`HudSlots.fallingTop`), on a dim plate (`HudPlate`), and claims its box from the marks (`HudKeepOut`).
- HUD Settings lists it, "Fall alert", after the flight layer, now "Nose mark" (`HudPieces`); `hud.hiddenLayers`'s comment names `falling`. A player who hid `flight` before now hides only the nose mark.
- Docs: `docs/design/ui.md` (the fall alert bullet).
- Tests: `HudSlotsTest.theFallAlertStandsOverTheActionBarTheItemNameAndTheStacks` (new): over stacks 39 to 140 px on screens 240 to 540 tall, the alert's plate stays over the action bar's backdrop, the item's name and the stacks, and on screen. `HudPiecesTest` (the list and the comment).
- Seen to fail: `tools/fault.py`, 2 of 2 caught: the plate's pad and gap left out (it met the action bar's backdrop over 39 px stacks), and the action bar taken as fixed (it met it over 61 px stacks).
- Client look: in the test client at GUI 2, a Mech walked off a platform over Earth with three stacks in the hotbar: "FALLING: SPACE FOR THRUSTERS" in red on its dim plate, centred, clear over the stack counts and under the death mark; chat's box (commands) overlapped the plate's left end, L193's overlap, unchanged.
- Known issues: none new; L193 (the arrival line's chat over the alert's left half on arriving at Earth) is unchanged.
- Ref: `falling-slot`.

## Decisions pending (for the owner)
- n1211w-da-falling-slot-place: the fall alert stands over vanilla's action bar line (18 px over its centre, which rises with the stacks over the hotbar), on a dim plate, rather than at its old fixed 62 px. (Decided alone: screen layout.)
- n1211w-da-falling-slot-names: HUD Settings names the new layer "Fall alert" and the flight layer "Nose mark" (it was "Nose mark, fall alert"). (Decided alone: wording.)
