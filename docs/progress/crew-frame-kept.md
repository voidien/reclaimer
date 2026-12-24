## 2026-12-24: a passenger hovering in a ship's frame keeps it over a crash (`crew-frame-kept`)
- **Found in the two-player survival run:** the server was killed with both players aboard a flying ship. The passenger, who hovered 0.2 blocks over the deck in the ship's frame, came back in the right place but in no ship's frame, and the next flight left them behind (40 blocks in 8 seconds).
- The crew ledger's line, with the passenger's place on the ship, was written only at a logout or a clean stop. It is written each time a player's own file is saved too (`CrewAway.remember`), before the levels, so it is on the disk in the same save.
- A passenger who is back before their ship has loaded waited for it and was then let go with no frame, after a clean restart too. They are put back at their place on it once it has loaded (`CrewAway.putsBack`, by `RejoinPlace`).
- A line of a player who is here is never marked lost with a ship a black hole takes: only those aboard then are (`CrewAway.keptForACrash`).
- Saved data: no new field. The lines have the form they had, so an older world loads as before, and an older build reads a newer world's.
- Tests: the restart pair `aHoveringPassengerIsBackInTheShipsFrameAfterACrash` (Aeronautics suite, on CI's list; one who had left the ship before the save is not put back), and two in `CrewAwayTest`.
