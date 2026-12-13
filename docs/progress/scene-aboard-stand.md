## Debug tools: `scene orbit hole aboard stand` (2026-12-13, scene-aboard-stand)
The owner's Build it on `n1212c-idea-scene-aboard-stand` (2026-12-13): since `orbit-scene-helm` the hole scene's `aboard` seats you at the deck's Helm, and standing a guest on a real-hole deck for a rejoin check cost the drift recheck five of its seven runs.
- `scene orbit hole aboard [radius] stand` stands you on the deck, held by its field, in place of the Helm (`OrbitScene.Ride` gains `stand`; its two-argument constructor keeps the old meaning). `shell` has no `stand`.
- Tests: `OrbitSceneHoleGameTests.theHoleSceneAboardStandHoldsThePlayerOnTheDeck` (held on the innermost deck, riding nothing, not the pilot). Faults: 1, run by `tools/ship.sh --faults` in the landing hold (the `stand` flag ignored, so the player is seated).
- Closes: n1212c-idea-scene-aboard-stand
- Not seen in a client: a debug command with no new player text; the GameTest holds the player through the real code.

## Decisions pending (for the owner)
- (n1213a-da-scene-aboard-stand-word) The option is a trailing word, `aboard [radius] stand`, as the row named it, rather than a new ride kind beside `aboard` and `shell`. Undo: `scene orbit hole stand [radius]`.
