## UI: the held down mark in the gravity circle's place (2026-12-11, held-down-circle)

- The UI redo's next cluster step (docs/design/ui.md, "Redo (2026-12)"; the 12-02 audit's map: "Held down mark: drawn inside the gravity circle's place (it shows when held by a frame). BOOTS stays cyan"). While a frame holds the body, the gravity row in the stack right of the hotbar (`GravityHudLine`) is the held row: the gravity circle half filled on the frame's floor side as the screen shows it (`GravityCircle.HELD`, the side from `HeldDownMark.of`), then "DOWN" dim or "BOOTS" cyan, then "0.2 g" where a field pulls too and it fits. The 44 px box in the attitude indicator's place is gone, with its arrow and floor line, so the body's cluster, the chat and the action bar no longer make room there while held. `HeldDownLayer` keeps the id `held_down` the HUD screen and `hud.hiddenLayers` name; it is no longer a layer of its own. Hiding it on the HUD screen gives a held body in a field the GRAV row back.
- Tests (faults 4 of 4 caught: the held share 0.9 and 0.2, the hidden mark ignored, the Helm ignored): `GravityCircleTest.heldTheCircleIsHalfFullOnTheFloorsSide` (seeded over 500 headings: every filled pixel on the floor's side, the far edge empty, 35 to 65% filled) and `theHeldRowTakesTheGravityRowsPlace` (`GravityHudLine.row`); `HeldDownMarkTest` loses the box's place and the arrow's length, which went with the box.
- Client look: see below.
- Known issues: none.
- Ref: owner's 12-02 UI redo; audit `~/Projects/reclaimer-audit/ui-1202/audit-1202.json`, synthesize map "Held down mark".

## Decisions pending (for the owner)
- n1211p-da-held-circle: while a frame holds the body, the gravity row becomes "DOWN"/"BOOTS" after the gravity circle half filled on the floor's side (half, not the pull's share, so the floor's side always shows), and the old 44 px box at the bottom left (arrow to a floor line) is gone. (Decided alone: layout, as the audit proposed.)
