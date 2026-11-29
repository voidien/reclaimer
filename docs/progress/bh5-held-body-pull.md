## Black holes Phase 5, PR 14: a body in a held station feels the black hole's pull (2026-11-29)
- **What changed (the kept default of 2026-11-13):** a body in a ship's frame falls with its ship: the dampener holds it to the ship and the pull goes on after (`ThrusterFlight.step`). A ship a Station Anchor holds still does not fall, so a body in it hung in the pull, held to a still ship. Now `ShipFrame.fallsWith(player)` is false for a frame its Anchor holds (`ShipFrame.heldStill`, the server's `AnchorHold.holdsNow`), and the body's step takes the pull as a free body's does: the dampener holds against a weak pull, a strong one pulls it toward the black hole, capped as a fall is (`BlackHoleGravity.escape`). The hover share the server charges (`ServerFlightHandler.hoverShare`) follows the same rule.
- **The client's word:** flight runs on the client, so the server tells it: `BlackHoleNearPayload` gains `frameHeld` (its codec now written by hand: a seventh field; the six-number constructor keeps `false`), set by `BlackHoleWatch` once a second for a player near a black hole, and sent when it changes. A client is up to a second behind an Anchor taking hold or letting go.
- **Docs:** `docs/design/plans.md`, the black holes' body pull line.
- **Tests:** `BlackHoleNearPayloadTest` (the word comes back whole, held or not; a change of the bit is a new word); GameTest `AnchorBlackHoleGameTests.aBodyInAHeldStationFeelsTheBlackHolesPull`. RESULTS
- **Fault checks (`tools/fault.py`):** FAULTS
- REVIEW
- Not seen in a client: FLIGHT

## Decisions pending (for the owner)
- None.
