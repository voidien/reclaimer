## 2026-11-19: the Helm's computer reads its vessel's G-force, `getG()` (CC track, `n1118c-helm-getg`)
Block wear by G-force (`blockwear/ShipGWear`) wears a vessel's blocks once its load passes `blockWear.gLimit`, and a script flying the Helm had no way to see it coming. `ShipG.of` already holds the reading and the load of every loaded ship, so the call is small.

- **The call.** `helm.getG()` (`HelmPeripheral`) gives `{ reading, load, limit }`, in g: `reading` is the most any of the vessel's blocks is pulled this tick, `load` is the reading as it builds up and cools down (the number that wears blocks, the one a body's meter shows) and `limit` is the load the blocks hold before they wear (`blockWear.gLimit`, 5 g by default; 0 when `blockWear.enabled` is off or the limit is 0). All three are 0 on no ship and in the tick or two before a loaded vessel has been read. A black hole's pull on every block alike is not felt, as in `debug gforce ship`. The Helm's own readout is untouched: the call reads `ShipG` by the Sable id of the ship the Helm stands in (`Ships.idAt`), as `getWear()` reads the census.
- **Edit of an off-limits file, by the Omen's word.** The Omen said `compat/cc/HelmPeripheral` may be edited "for this one call only" (2026-11-19, its list for the T14's stretch). Nothing else in the file changed: one import, `getG` and a small pure `g(reading, load, limit)` beside it.
- **The test.** `AeronauticsGameTests.aScriptReadsTheVesselsGForce` (id X 442 000): a real Helm on a real vessel reads `{0, 0, limit}` at rest; after the vessel is spun at 3 radians a second for 40 ticks `getG()` agrees with `ShipG.of` on the reading (within 5%) and on the load, both above 0, and gives the config's limit. It passes in 66 ticks.
- **Faults seen to fail.** 4 of 4, `tools/fault.py` on that test: the reading taken from the load; the load taken from the reading; the limit always 0; the ship id never found (everything reads 0).
- **Docs.** `docs/CC_PERIPHERALS.md`: a `getG()` row in the Helm's table, after `getAcceleration()`. The peripherals-listed test passes.
- Closes: n1118c-helm-getg
- Not seen in a client: a number a computer reads; nothing on a screen changes.

## Ideas for the owner
- (t1119a-bridge-shows-g) **The `bridge` board could show the vessel's G beside its speed** (`reading` and `load` over `limit`, from the new `getG()`), and `braking` could say when its burn would pull more than the limit. Both are small edits to found scripts; not built without your yes (rule 10).
