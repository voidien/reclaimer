## Tests: a docked Helm shows no approach (2026-11-12)
The owner's yes to idea i171 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `StationGameTests.aPilotStaysInTheChairThroughDockingAndRelease` now also checks that the Helm's readout gives no approach while its ship is docked (UI 5.3a's server rule), so the HUD's approach block goes.
- No change to the game.
