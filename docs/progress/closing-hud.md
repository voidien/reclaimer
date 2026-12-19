## Ships: closing-hud, the collision warning's row in the warning band (2026-12-18, closing-hud)

PR 4b of the crash plan (`docs/design/ships-and-stations.md`, "Crash damage: the feel, the warning and the Repair Bay"; the owner's answer of 2026-12-18: a time-to-impact line behind the HUD Link, the alarm for everyone aboard). Stacked on `closing-warning`.

- `client/hud/ClosingHudLine`: while `ClientClosing.current()` warns, a row in the warning band (`BodyClusterLayer`), flying or seated, just under the G-force meter (transient warnings stand high, lasting ones low): "IMPACT 4.2 s · WILL BREAK", short "IMPACT 4.2 s" where the room is short and "HIT 4.2" on the smallest GUI (no unit, as the black hole row's smallest form, so its mark fits), amber with ▲ from 10 s, red with ■ under 3 s, as the alarm sounds (`ClosingMath.alarms`); the ▲/■ and colours are the G-force meter's (`GForceHudLine.marked`, `colour`). It never blinks. It waits for the HUD Link: `bottom_left/band_closing` = true in `HudGate.LINES`; the alarm does not.
- `/vrphoto closing <seconds>` (`ClientClosing.hold`): a made-up warning that holds until the server tells one; `closing -1` clears it. Listed in `docs/debug-commands.md`.
- `docs/design/ui.md`: the warning band's order names the row.

Tests: `ClosingHudLineTest` (amber at 10 and 3 s, red under 3 s, the colours, one decimal and never negative, the long and short forms with their marks); `HudGateTest` (the line waits); `HudShortFormsTest` (the smallest form with its mark fits one row on GUI 320 at "10.0"); `HudSlotsTest` (the band at its tallest, flying and seated, has the row).
Faults: 4 of 4 caught (red at exactly 3 s, a negative time, the short form's key, the gate's line not waiting).
Client look: 2026-12-19 in the test client with a HUD Link fitted, `/vrphoto closing 4.2` shows "▲ IMPACT 4.2 s · WILL BREAK" in amber under the G-force row, `closing 1.5` "■ IMPACT 1.5 s · WILL BREAK" in red; `quick.sh hud closing` keeps it on one row at every GUI size, "IMPACT 1.5 s" at 427x240 and "HIT 1.5" at 320x240, clear of the meters below.
Left: the CC method and event (`closing-cc`).

## Decisions pending (for the owner)
- (n1218k-da-closing-hud-line) The collision warning's row reads "IMPACT 4.2 s · WILL BREAK", short "IMPACT 4.2 s", "HIT 4.2" on the smallest GUI; amber with ▲ from 10 s, red with ■ under 3 s (as the alarm), no blinking; it stands just under the G-force meter in the warning band. Decided alone (wording and layout).
