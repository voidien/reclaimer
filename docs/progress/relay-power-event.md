## Relay power event (CC track, item 1, the first half of PR 8)
- **A new event in `api.event`, `RelayPowerEvent`,** for addons and for the Relay's CC events that come next: a Relay has just come online or gone dark. Carries the Relay's block, its own id and `isOnline()`. Posted in `RelayBlockEntity.serverTick` after the block's state and the dimension's list of relays are changed.
- Told only. A Relay placed dark, one given too little to start, one broken and one unloaded fire nothing.
- **A storm fires nothing:** in the code a storm thins the links that pass through and darkens no Relay, so "offline by storm" (the plan's second reason) has no moment to tell. `SpaceWeatherEvent` already tells of storms.
- Docs: a row in `docs/design/extension-points.md`.
- Tests: GameTest `RelayGameTests.aRelayTellsWhenItComesOnlineAndGoesDark` with the test listeners (`TestEventListeners.WATCHED_RELAYS`, `RELAY_POWER`): nothing for a Relay that never ran; one event when it comes online, one when it runs out, each with its block and id.
- **Fault checks (`tools/fault.py`), each caught by the test:** the event saying what the Relay was, not what it is; the event told for the block above; the event told on every running tick.
- `RelayGameTests` passes whole (11 tests). The first whole run crashed the server: the new test stood at the X of an older Relay test, which removed its block; it has its own X now (176,500).
- **No reviewer agent** (rule 9): nothing saved changes, no networking; `link`'s save order is untouched (the event is posted after the tick's own writes and changes nothing).
