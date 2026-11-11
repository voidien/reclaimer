## G4, part three: the Artificial Mass block's screen (2026-11-11)
- A right-click opens a screen (`station/ArtificialMassMenu`, `client/screen/ArtificialMassScreen`, menu type `artificial_mass`): the mass on one row with a minus and a plus (5% a click, 25% a shift-click, kept to 0 up to 1), and under it whether it runs, its power and what it uses. Built as the Gravity Generator's is: no slots, the numbers from the client's own block entity, a press as a menu button, never for a spectator, closed for a player out of reach (Sable's check, so it works aboard a vessel).
- The right-click's action-bar readout and its three lang lines are gone; the goggles still read the block out.
- With this, G4 is built by its four answers: fields (every generator's, natural gravity, Dense Cores), the setting (screen, computer, redstone off), power (a base plus by the mass) and the price (dust and 1 Dense Core).
- Tests: `MassPullGameTests.aScreenSetsTheMass` (X 341_300), `ArtificialMassMenuTest`. Faults caught: a spectator opening it, no reach check, the big step.
- Full CI on `a58cafc0` (the fifth code merge): green in 1037 s; written into `HANDOFF.md`.

## Known issues
- `StationGameTests.ourScreensStayOpenAboardAStation` has neither the Gravity Generator's screen nor this one aboard its test station; both use the same reach check as the three it has.
- The screen does not show the gravity the block stands in (the client is not sent it); a computer's `getGravity` does.
