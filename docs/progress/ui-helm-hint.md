## UI 5.1c: a first-time hint at the Helm (2026-11-07)
- New hint condition `void_reclaimer:at_helm` (`hint/HintConditions.AT_HELM`): sitting at a Helm (the player's vehicle is a `HelmSeat`).
- New built-in hint `void_reclaimer:helm` (`hint/BuiltinHints.HELM`, order 50, 30 seconds): "Helm linked. The mouse turns the ship. W A S D push it along my view, Space and Left Shift up and down, Q and E roll it. Backspace gets me up." Every key is a keybind component, so the card names the keys as the player has them bound. It has no `until`: nothing at the Helm means "learnt", so it stays its time (times the Notification Time).
- `docs/design/extension-points.md`: `helm` among the built-in hints and `at_helm` among the conditions. `docs/design/ui.md`: the plan line (5.1 done).
- Tests: new GameTest `HintGameTests.theHelmHintComesUpAtAHelm` (seats a test player in a real Helm's chair; not shown before, shown once seated). `HintTest` now expects six built-in hint files.
- **In-game checklist:** `/void_reclaimer hint reset @s`, `/void_reclaimer scene ship`, `/void_reclaimer debug sit`: within a second the "Thrusters online" card shows (order 0, until a thrust); `/void_reclaimer hint show @s helm` shows the "Helm linked" card above the hotbar with the bound keys, in three lines at 1280x720, GUI 3.
- **Known issue, seen here:** at a GUI 427 wide the card (240 wide) overlaps the top of the stack right of the hotbar when it is tall, as at the Helm ("Mechanical Drill"). Any card does, not only this one; fixed in the next PR.

## Decisions pending (for the owner)
- **The Helm hint's words and title** (made without the owner): title "Helm linked", in the AI's voice like the other cards ("Thrusters online", "Tether clipped"). It names the movement keys, roll and Leave Seat, not Free Look, pitch/yaw arrows or the steering toggles, to stay a short card; the Helm's Ponder names Free Look.
- **No `until` for the Helm hint:** it stays its 30 seconds even if the player gets up sooner. A condition "left the seat" could end it early; not added.
