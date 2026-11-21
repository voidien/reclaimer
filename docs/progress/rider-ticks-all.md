## Every rider on a fast ship keeps up (2026-11-21, `rider-ticks-all`)
Approved idea i066 (from the T14, `docs/approved-ideas.md`).
- `client/RiderTicks` ticked only the local player's own vehicle when the world skipped it (a client doesn't tick an entity in a chunk it hasn't got yet). It now watches every vehicle with a rider on a ship too: a Helm's seat on its ship, or any vehicle Sable carries. Each is compared with its own tick count from the tick before (`RiderTicks.Seen`), and one that didn't move is ticked by hand, its riders with it. A vehicle off a ship is left alone unless the local player rides it, as before.
- The vehicles are gathered before any is ticked, since a tick can add or remove entities.
- A held body needed nothing: `Holds.placeOnClient` places it by its ship every client tick, ticked or not.
- Tests: `RiderTicksTest` (6), three new: each vehicle against its own count, one skipped tick after tick caught every time, one gone for a tick forgotten.
- Run: `fastTest` green. Fault (`Seen.skipped` always false): two of the new tests fail.
- Not seen in a client: a mob in a seat on a ship past 150 blocks a second. Client-only, no saved data.
