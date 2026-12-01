## CC: the Holo Projector refuses 0/0 as its size or height, and the Ore Prospector's getFacing runs on the server's thread (2026-12-01)
- **What changed:** the owner's answer to row n1201a-g-cc-holo-facing ("Fix the projector's NaN" and "Run getFacing on the main thread", both as recommended). Answers n1201a-g-cc-holo-facing.
  - `HoloPeripheral.setScale` and `setHeight` refuse not-a-number with CC's own words, `bad argument #1 (number expected, got nan)`, as the Helm's `setInput` does. Before, Lua's `0/0` came through as NaN, `Mth.clamp` let it through the 0.25 to 4 range, and the projector saved it, sent it to clients and drew nothing. An infinity was already held to the range; only NaN got past. The display stays as it was.
  - The Ore Prospector turtle's `getFacing` is `mainThread = true`. It reads Sable's live lists of vessels (`Ships.shipAt`, `Ships.orientation`), and it was the one Lua function that did so from CC's thread. It now waits for the server's tick like `scan()`; its doc comment and `docs/CC_PERIPHERALS.md` say so in place of "Costs nothing"/"Free". The `mine` program calls it once a run, so it is no slower to the eye.
- **Tests:**
  - `CCPeripheralGameTests.theHoloProjectorIsAPeripheral` calls `setScale(NaN)` and `setHeight(NaN)` and checks the refusal's words and that the scale and height are unchanged.
  - New unit test `ShipReadsOnServerThreadTest` (in `fastTest`): reads every `@LuaFunction` in `compat/cc` and fails for one whose body names `Ships.` or a `SubLevel` and is not `mainThread = true`. What a body hands to `getServer().execute(...)` is left out, since that runs on the server's thread anyway (the Helm's `listen`, which must stay a plain function, reads its clamp's vessel so). It finds 9 such functions today.
  - Faults (`tools/fault.py`, 3 of 3 caught): the NaN check taken out of `HoloPeripheral` fails the GameTest ("setScale(0/0): refused with null, scale now NaN"); `getFacing` back to a plain `@LuaFunction` (twice, two ways of writing it) fails `ShipReadsOnServerThreadTest`, naming `ProspectorTurtleUpgrade.getFacing`.
- **Left:** a read of a vessel through some other helper (not `Ships.` and not a `SubLevel` by name) is not seen by the unit test; it says so in its doc comment.

## Decisions pending (for the owner)
- None.
