## Debug: camcheck levels the scene ship before each case (2026-12-14, `camcheck-titan-hold`)
The camera check's held cases (`ship-spin`, `board-leave`, `moving-deck`) and `helm` all use `scene ship`, which goes back to the ship wherever it is and however it is turned. Their spins and rolls left it turned, case after case. In the full sweep of 2026-12-14, the abort's new words (`camcheck-sweep-setup`) showed the ship 137° off the world's up when the Titan's cases began. A Drone still found a spot to stand; the Titan never did ("never held standing" in 4 ship-spin runs and in 6 of board-leave in the sweep before). A new debug command, `debug shiplevel`, puts the nearest ship back unturned where it is and stops it. These cases now send it right after `scene ship`.

- Tests: `ShipJumpGameTests.aLevelledDeckIsUnturnedWhereItWas` (a deck turned 60° about two axes comes back within 1°, moved under 0.5 b). Seen to fail: `tools/fault.py`, the teleport given the ship's own turn back.
- Client look: not yet; the full sweep on main after it lands shows it (~/Projects/reclaimer-audit/solo-1213b/camera-harness/, the next sweep). The sweep that found it: ~/Projects/reclaimer-audit/solo-1213b/camera-harness/sweep-final.txt.
- Left: `orbit-hole` as a Titan and the lost passenger seat in `moving-seat`/`seated` (see the sweep's ABORTED lines).

## Decisions pending (for the owner)
- None.
