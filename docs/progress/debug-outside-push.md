## debug-outside-push: `debug flight` and the photo facts say what pushed a body from outside its flight step (2026-11-27)

The owner's "Build it" on row `n1127a-debug-outside-push`. Replay finding 69 was an addon's storm adding speed to a flying Mech every tick; nothing of ours could say so, and it cost days.

- `flight/OutsidePush`: `ThrusterFlight.travel` notes the speed it leaves the body with, and at the next step what the body carries in beyond that. Kept: the last step's push, a second of them (their sum is the speed gained in a second, with its way), and the largest single push of the last 10 s. A gap between steps (held, riding) starts it afresh; a measure older than 15 s is not shown.
- `debug flight` ends with the line: "Pushed from outside the flight step: 0.20 b/s gained in the last step, 4.00 b/s over the last second toward -1.00 0.00 0.00; the largest single push in the last 10 s was 0.20 b/s, 3 steps ago", or "nothing in the last 10 s", or "not measured". The photo facts print it as `Client: pushed from outside ...`.
- A body flies on its client, so the measure is the client's. It is kept by the player's id in a static map, so in singleplayer the server's `debug flight` reads the client's measure; a dedicated server says "not measured" and points at the photo facts. Debug only: nothing in the game reads it, and no packet was added.
- Tests: `OutsidePushTest` (the words), `FlightReportGameTests` (two steps with nothing between read "nothing"; 0.05 b/tick added between two steps reads 1.00 b/s toward -x).
- `docs/debug-commands.md`: the `debug flight` row.

Client look: in a copy of `vrfirst6` (deleted after), a hovering Mech: `debug flight` ended "Pushed from outside the flight step: nothing in the last 10 s"; after a TNT blast three blocks off, "0.00 b/s gained in the last step, 11.63 b/s over the last second toward -0.83 0.56 0.00; the largest single push in the last 10 s was 11.63 b/s, 18 steps ago", and the photo facts printed the same after `Client: `.

Faults caught: 2 of 2 (the measure at a step's start taken out: "a speed added between two steps: ... nothing in the last 10 s"; the note at a step's end taken out: "two steps with nothing between: ... not measured").

Not tested: the largest push ageing out after 10 s; a dedicated server.

Known issues: none.
