## Debug tools: every orbit scene deck has a Gravity Generator and a gyroscope (2026-12-12, orbit-decks-fitted)
- The owner's ask in chat (2026-12-12, solo 12-12c): "for the orbit tests, would it be possible to make sure all have gravity generators so I can stand on the decks? And maybe RCS, or gyro so I can rotate the view when sitting in the helm".
- Every deck of `scene orbit`, `scene orbit hole` and `scene orbit launch` (`debug/OrbitScene.deck`) now has a Gravity Generator on its endless source at the deck's far edge from the black hole (it was only on the ridden deck of `aboard`/`shell`), and a Reaction Wheel Gyroscope under the deck's middle on an endless source of its own (`FrameScenes.gyroscope`), charged when built. The `scene orbit rock aboard` deck (`OrbitRockScene`) gets the gyroscope too, beside its Artificial Mass's source.
- Tests: `DebugAttractorGameTests.theOrbitSceneSendsThreeDecksRoundTheTestBlackHole` checks each deck has a Helm, a Gravity Generator and a charged gyroscope, and still that each keeps its orbit. Seen to fail: `tools/fault.py`, 2 faults (no gyroscope; no generator), in `~/Projects/reclaimer-audit/solo-1212c/orbit-decks-fitted/faults.txt`, run by `tools/ship.sh --faults`.
- `docs/debug-commands.md`'s orbit scene line says so.
- Not seen in a client: a debug scene's fittings, no text a player reads.

## Decisions pending (for the owner)
- (n1212c-da-orbit-decks-fitted) Decided alone, yours to undo: a gyroscope rather than RCS jets turns the orbit decks: one block gives all three turn axes and adds no push of its own that would knock a deck off its circle. The rock deck keeps its Artificial Mass for standing and gets no generator.
