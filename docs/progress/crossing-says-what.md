## 2026-12-24: the server's log says what a passenger got after a portal crossing (`crossing-says-what`)
- One line for each waiting passenger, however it went: put back at their place with the ship's speed, given the ship's frame alone, or nothing, with the reason (on the deck already, carried by something else, or the ship is gone). One more when their frame follows the ship again early (`RejoinPlace.say`, `followsAgain`). The two-player runs of 2026-12-24 needed a client's trace to tell these apart.
- The rejoin's line now reads "blocks from where they were": the same line serves a crossing, where nobody logged out.
- Logging only; no rule changed, so no new test.
Not seen in a client: a log line only.
