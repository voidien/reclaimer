## 2026-12-22: Body overhaul, a Runner says why it stands still once, not after every trip (`runner-says-once`)
- A Runner that could do only one half of its work (torches to fetch, but no place at home for the cobblestone) said the same line above the hotbar after every trip. It now says a reason once, and again only after it had nothing left to do or another reason came between. Its screen shows the reason all along, as before.
- One more transient attachment (`runner_told`), not saved.
- Tests: `RunnerRulesTest.aReasonIsToldAgainOnlyOnceItIsOver`, `RunnerGameTests.aReasonThatLastsIsSaidOnceAndNotAfterEachTrip`. The game test was seen to fail with the old rule back in (said twice over one trip).
- The known issue `runner-status-repeats` is closed.
- Not seen in a client: the line's words did not change, only how often it comes.

## Decisions pending (for the owner)
- (n1222z-da-runner-says-once) A Runner tells a lasting reason once, until it has caught up with its work. Before: after every trip.
