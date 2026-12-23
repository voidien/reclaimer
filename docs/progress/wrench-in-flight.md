## 2026-12-23: a flying body's wrench picks blocks up (`wrench-in-flight`)
- The owner's answers: "Build it" (n1222k-idea-wrench-sneak-in-flight) and "Only when nearly still". With the thrust-down key held, a wrench picks up what a sneaking one does: Create's wrenchable blocks and those in its tag, and with another mod's wrench the wrenchable ones.
- Nearly still is 1 block a second or less against the vessel the block is on, or the world. Beside a moving vessel it is read over a second, not a fifth of one, with a tenth of the vessel's speed let by along its way: a client's move that comes a tick late carries the vessel's speed. That is the rule `ServerFlightHandler` has for a body holding still by a ship, shared. A body that sinks across the vessel's way gets no more than the 1. The key drives a starter Drone past that in two ticks, so a body that was that still as the key went down has ten ticks to click (`flight/WrenchInFlight`, `FlightTracker.thrustDown`). A body that sinks past a machine keeps its wrench's plain use, as before, and is told why.
- The click is a sneaking one for every listener, so claims, adventure mode and Create's own handlers answer as they do a sneaking player. The server decides.
- A client that stalled while its body sank sends its moves and its click at once: the jump counts (`FlightTracker.moved`).
- Cover Frames, Carved Blocks and trim come off at any speed, as before.
- Tests: `WrenchInFlightTest` (the rule), `WrenchInFlightGameTests` (hovering, sinking, too late, two kinds of block, what refuses it, beside a ship at 40 blocks a second with a move that comes late, and sinking past there).
- Run on the top of its stack of three branches: 86 main GameTests of these classes and their neighbours and 11 aero ones pass, and fastTest; runData changes nothing. Faults, all caught: no half second after the key, one for a body that sank as it was pressed, half a second made two, the world's speed for the ship's, the last few ticks for the second, no leave for a late move, the leave given across the ship's way too, the speed at the press taken without the last jump, a claim's no passed over, a player left sneaking after one.
- Closes: n1222k-idea-wrench-sneak-in-flight
- Client look: 2026-12-23, a Drone in survival with thrust-down held by the real key: a shaft picked up hovering, none picked up after sinking for over a second.
- Not seen in a client: the line on the action bar, which the test's own chat covered.

## Decisions pending (for the owner)
- n1223d-q-wrench-still: nearly still is 1 block a second, with half a second's grace after the key goes down, and beside a moving vessel a tenth of its speed more along its way.
- n1223d-q-wrench-covers: Cover Frames, Carved Blocks and trim are not held to the guard; they come off a body at any speed, as before.
- n1223d-da-wrench-line: a body too fast reads "Moving too fast to pick that up: hover first".
