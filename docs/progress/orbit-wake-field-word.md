## Debug tools: orbit-wake-field-word, `scene orbit aboard ... wake` names its flat deck's real field (2026-12-18, orbit-wake-field-word)

orbit-aboard-wake (1fb6553f1) left a wording slip in its note's "Left": on the wake's flat deck the "You stand on ..." line of `OrbitScene.standAboard` said the Gravity Generator's field was 8 blocks (`OrbitScene.FIELD`), where that deck's is 24 (`OrbitWake.FIELD`).
- `standAboard` takes the deck's field (an overload; the public one keeps 8 for its other callers), and the ride passes `OrbitWake.FIELD` for a wake.
- Test: `OrbitSceneRideGameTests.theOrbitSceneAboardWakeWakesThePlayerOnItsFastDeck` now also checks that the scene's chat names a field of 24 blocks.
- Faults caught: see the ship log (the ride passing the usual 8 for a wake).
- Not seen in a client: a chat line, read by its GameTest.
- Old wording: "held by its Gravity Generator's field (8 blocks, endless FE)" on the wake's deck.
- Left: nothing.

## Decisions pending (for the owner)
- None.
