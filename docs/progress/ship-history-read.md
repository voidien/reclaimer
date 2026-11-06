## The ship layer, part 5d: a public read of each ship's motion (`api.ship.ShipMotion`)
- **Why:** the owner's answers on the ship events page (https://claude.ai/artifact/HK55u3RAKwCh82XKJuYDrp): "A public read of a ship's exact recent positions and speeds, instead of a moved event". The answers are in `docs/progress/ship-hit-event.md`.
- **Done:** `api.ship.ShipMotion` reads `ShipHistory` by level and Sable's id: `latest`, `ago`, `history` (oldest first), `pointVelocity`, `acceleration`, `KEPT`. The sample record moved into the API as `api.ship.ShipSample`, its turn read-only (`Quaterniondc`); `ShipHistory` keeps it and gained reads by id.
- **Tests:** `ShipHistoryGameTests.theHistoryHasAShipsExactMotion` also reads the deck through the API: the same ticks, oldest first, the same samples, point speed and acceleration, and nothing for an unknown id.
- **Fault checked:** the API read one tick off (`ago` + 1): caught, its latest was tick 69 of 70.
