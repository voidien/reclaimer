## 2026-12-21: `debug tickets` (`debug-tickets`)

The owner's Build it on `n1221f-idea-debug-tickets` (2026-12-21), the review idea from `station-chunks`: a read-only command that lists what this mod keeps loaded and whether whatever took each hold still owns it.

- Closes: n1221f-idea-debug-tickets
- `debug/TicketsReadout`, `/void_reclaimer debug tickets`: for the level you are in, the station chunk tickets (`void_reclaimer:station`): each station by name and short id, its chunks, and "kept by its loaded heart at x y z" or "no loaded Station Core has this id: missed N of 3 checks before it is let go"; then each ship Sable holds for us (`void_reclaimer:hold`) by name, and who holds it: a loaded station heart, a station whose heart is not loaded, a Relay (standing, its chunk not loaded, or on the list with none standing), the Uplink Seat of an online or away player's link, or "nobody known" (a gone block's id, or a test's). Loads nothing and lets nothing go.
- Read-only accessors: `ShipTickets.all` (each held ship, its name and holders), `StationChunks.missedChecks`, `StationChunks.MISSES` now public.
- Docs: `docs/debug-commands.md`.
- Tests: unit `TicketsReadoutTest`; GameTests `TicketsReadoutGameTests.ticketsNameEachStationsChunksAndWhetherALoadedCoreKeepsThem` (main), `TicketsReadoutShipGameTests.ticketsNameEachHeldShipAndWhoHoldsIt` (aero).

Not seen in a client: a debug command's chat lines only.

## Decisions pending (for the owner)
- `n1221i-da-debug-tickets-words` (decided alone): the wording and order of the `debug tickets` lines.
