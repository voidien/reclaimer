## 2026-12-25: the portal log line says whether a passenger flies or walks, and how far over the deck (`crossing-log-deck`)
The owner's "Build it" on the agent board (`q-9spz5`).
- The line on what a passenger got after a portal crossing (`crossing-says-what`), and the one for a guest put back at their place, now end with "they fly, 0.9 blocks over the deck", or "they walk", or that no deck is within 16 blocks under them. Down is the ship's own down, so it holds for a ship on its side (`RejoinPlace.stance`). A report of someone left behind can be read from the server's log alone.
- Logging only; no rule changed.
- Tests: `ShipPortalGameTests.theLogSaysHowFarOverTheDeckAPassengerIs`. Faults (`tools/fault.py`): 2 of 2 caught (the height measured in the world and not in the ship; everyone said to walk).
Not seen in a client: a log line only.
