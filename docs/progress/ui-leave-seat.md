## UI 5.1a: a Leave Seat key, and Shift always heave-down at the Helm (2026-11-07)
- New key **Leave Seat** (`ModKeyMappings.LEAVE_SEAT`, `key.void_reclaimer.leave_seat`), Backspace by default (the owner's answer on the UI plan page, 2026-11-06).
- `ClientPilotController`: Shift is always heave-down at the Helm and never reaches vanilla, so heaving down while turning or strafing no longer gets the pilot up. A press of Leave Seat holds vanilla's sneak for `LEAVE_TICKS` (10) ticks or until the server lets the pilot go, so vanilla's own dismount runs (`Player.rideTick`), with the seat's dismount spot and any mod's mount event. One tick of sneak could be lost when two client ticks run between two of the server's. Presses away from a Helm are drained, so one can't get the player up the next time they sit down.
- With Leave Seat unbound, Shift gets up as before (when no other axis is held), so no one is kept in the chair; the HUD line and the message then name Shift.
- Sitting down at a Helm, vanilla's "Press Left Shift to Dismount" is replaced by "Press Backspace to leave the seat" (the bound key), before it is drawn, and read by the narrator.
- The pilot's rows right of the hotbar end with a dim line naming the key, "BACKSPACE: LEAVE SEAT", short "BACKSPACE: EXIT", which wraps onto two rows at GUI 320.
- The Helm's Ponder scene names the key ("…and press Backspace to get up").
- Tests: new `LeaveSeatTest` (2: a press holds the sneak for `LEAVE_TICKS` ticks, then none); `HudShortFormsTest` checks the short line wraps into two rows that fit at GUI 320; `HudSlotsTest`'s piloting stack has the line, two rows tall.
- `docs/design/ui.md`: "Keys", "HUD slots" and the plan line; the Helm's pending decision in PROGRESS.md is marked built.
- **In-game checklist:** sit at a Helm: the action bar says "Press Backspace to leave the seat"; hold Shift with and without W: the ship heaves down and the pilot stays; press Backspace: the pilot gets up beside the chair; unbind Leave Seat in Controls, sit, and Shift gets up again; the HUD's last pilot row names the key.

## Decisions pending (for the owner)
- **How Leave Seat gets up** (made without the owner): it holds vanilla's sneak for up to 10 ticks rather than sending a new packet, so vanilla's dismount and the seat's dismount spot apply unchanged. Default kept; a packet is the other way, if a mod ever cancels the sneak.
- **Leave Seat unbound falls back to Shift** (made without the owner), so a player who clears the key is never stuck in the chair.
- **The HUD line's words**: "BACKSPACE: LEAVE SEAT", short "BACKSPACE: EXIT", dim, at the top of the pilot's rows; the key in capitals, as the falling warning shows the jump key.
- **5.1 split into three PRs**: a, the key, Shift and the HUD line (this); b, key contexts for the Helm and the body; c, a first-time hint.
