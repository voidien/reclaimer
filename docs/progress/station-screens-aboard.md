## The screens-aboard test covers the gravity blocks and the Anchor (2026-11-15)
- `StationGameTests.ourScreensStayOpenAboardAStation` opened three of our screens aboard a station (the Fabricator, the Probe Launcher, the Data Monolith). It now also has a Gravity Generator, an Artificial Mass block and a Station Anchor aboard, and wants six: each checks reach with Sable's `canInteractWithBlock`, and now a screen that measured from the plot would be caught for those too (a known issue from G4 part three).
- Tests only; no game code.
- Docs: `docs/design/ships-and-stations.md` ("Screens").

## Known issues
- This replaces the known issue "`StationGameTests.ourScreensStayOpenAboardAStation` has neither the Gravity Generator's screen nor this one aboard its test station".
