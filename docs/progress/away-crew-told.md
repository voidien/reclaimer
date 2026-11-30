## Black holes Phase 5: the LAN guests' ledger tells why at a login take (2026-11-29)
- **What changed:** the ledger's sixth PR (the design's `away-crew-told`; `n1129k-wake-lan-guests`): a player taken at login is told why, in chat, as the death comes the moment they are back (the PR 3 reviewer: "a death at the moment of login with no word reads as a bug"). "While you were away, your vessel %s fell into a black hole, and your body with it.", with the vessel's name, or the same without one (`message.void_reclaimer.crew_away_lost` and `_unnamed`, `CrewAway.told`). Sent only once the take has killed the body, so a body an addon spares, or one another mod keeps alive, is told nothing. Wording decided alone: Running page row `n1129l-da-told-line`.
- **Tests:** `BlackHoleAwayGameTests.aCrewAwayWhenTheEdgeTookTheirVesselIsTakenAtLogin` records the chat and finds the line once, naming the vessel; `aBodyAnAddonSparesAtLoginIsLeftWithNoShip` finds none. Both pass, with the rest of `BlackHoleAwayGameTests` (`tools/gametest.sh main BlackHoleAwayGameTests`); `runData` writes both keys into `en_us.json`.
- **Fault checks (`tools/fault.py`):** 1 of 1 caught: the line sent whether or not the take killed the body (`if (taken)` dropped) fails the spared test, "a player an addon spares was told their vessel took them".
- **Not seen in a client:** CLIENT

## Decisions pending (for the owner)
- None (the wording row above is decided alone).
