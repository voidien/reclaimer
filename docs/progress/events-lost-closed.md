## 2026-11-19: the idea about events lost in block calls is closed
`t1118a-events-lost-in-block-calls` (from `dispatch-gt`) asked for a look at `shelter` and `roll-call`, and for a short rule. All of it is done, so it leaves the Ideas list at the next fold. Docs only; no code.

- **`roll-call`:** the script was changed so a thread that only listens keeps the second relay event (`roll-call-events`, `b7470be29`), with a real-computer GameTest that fires two events in one tick.
- **`shelter`:** looked at and left, with the reasoning written down (`roll-call-events`): its events are hours apart in a game, and a loss would need a door count whose calls take longer than the gap.
- **`dock`** (a ROM program the idea did not name, found by the same read): it now reads how its command ended from the Helm when the event for it is lost (`dock-lost-end`, `8c50f4518`). `orbit-keeper` waits with `sleep` and hears no events; `dispatch` asks its blocks before the action whose event it waits for (`dispatch-gt`, `ee51c5c78`).
- **The rule** is in `docs/CC_PERIPHERALS.md`, `## Events`, with the three ways a script can keep from losing an event.
- Closes: t1118a-events-lost-in-block-calls
