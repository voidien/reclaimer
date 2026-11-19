## 2026-11-19: four more known issues rechecked from the code
This is the third batch of `docs/known-issues.md` lines marked "not rechecked", after `known-issues-recheck` and `known-issues-recheck-2`. On 2026-11-19 each line was read against the code on main (9614e2c6b). All four are still true as far as the code can tell. Each line now says what was checked:
- **G-force on mobs (the first two of its three points):**
  - Vanilla's `AbstractHorse.causeFallDamage` never calls NeoForge's `onLivingFall`; camels inherit it. `Llama` has its own override, which doesn't call it either.
  - `GForceMeter.movedHere` leaves out whatever a player's client steers.
  - Whether a mob landing on a Sable deck reads as G-force needs a test, so that point is left as it was.
- **Pilot HUD and parking hold (the first two of three):**
  - The pilot HUD has no line for a match or a park.
  - `HelmBlockEntity`'s tick skips `Ships.thrustersOf` for a parked vessel only while it is at rest.
  - Ctrl+Z beside other mods' Ctrl bindings is still untried.
- **A body inside a ship the pull speeds up:** `ShipMotion.speedAt` still averages `LONG_TICKS`, which is 20.
- **No warning of the inner band:** nothing under `client/` reads the tides.

After this batch, 15 known issues still say "not rechecked". The code alone can't settle them: they are about what a client shows, how flight feels, a measurement (the Helm's engines, the suite's memory), or a `tools/fault.py` chain that failed once.

Not seen in a client: docs only, nothing in the game changes.
