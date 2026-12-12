## Held bodies: a body's drift mark is its own object's, on a LAN host too (2026-12-12, drift-host-identity)

- `space/hold/Drift`'s set of drifting bodies (`DRIFTING`) is keyed by the entity object itself, with weak keys (Guava's `MapMaker().weakKeys()`), as `BroughtIn`'s record is. Before, a `WeakHashMap` keyed by `Entity.equals` (the id) let a singleplayer or LAN host's own `LocalPlayer` and its `ServerPlayer` share one mark, so the server's `Drift.stop` cleared the mark the host's client travel reads. A LAN guest was never touched.
- Fixes the known issue `drift-host-shared-map` (its file deleted, the list rebuilt). `StaticEntityMapsTest`'s comment no longer names it.
- Tests: the GameTest `MagBootsGameTests.aBodysDriftIsItsOwnNotItsTwinsWithTheSameId` (a player with its thrusters off held and let go in the world's frame drifts; a mock player given its id is not drifting, and stopping its drift leaves the player's alone). Seen to fail with `tools/fault.py` (the set back on a `WeakHashMap`): "the twin with the player's id reads the player's drift mark".
- Not seen in a client: no text a player reads changed.
- Ref: `drift-host-identity`.

## Decisions pending (for the owner)
- None.
