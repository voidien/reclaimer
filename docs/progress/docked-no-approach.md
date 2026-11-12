## Tests: a docked Helm shows no approach (2026-11-12)
The owner's yes to idea i171 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `StationGameTests.aPilotStaysInTheChairThroughDockingAndRelease` now also checks that the Helm's readout gives no approach while its ship is docked (UI 5.3a's server rule), so the HUD's approach block goes.
- The test now sets a second ship with a free Docking Clamp six blocks from the station: without it nothing was in range to show, and the check passed with the rule taken out. With it, the fault check catches the rule's removal.
- No change to the game.
