## 2026-12-24: hangar bays: a pad that parks a small ship inside a big one (`hangar-bays`)
- **The Hangar Cradle**, a low floor block for a ship or a station. Cradles laid side by side in a full rectangle are one pad, up to 16 by 16. A ship that stops over it, slow, level and square, and that fits, is turned true, drawn down and held; on a carrier that flies and turns too. It works on floors, walls and ceilings.
- A ship that does not fit, is askew, too fast, blocked, a station, or held by something else is turned away and its pilot told why.
- **Letting go:** the parked pilot holds a flight key, someone uses the pad with empty hands, a computer says so, or a cradle breaks. The ship leaves at the carrier's speed with a small push, and is not taken again until it has left.
- **Doors:** a comparator reads 0 for nothing, 7 for a ship coming or going, 15 for one parked. A redstone signal or a sneak-use switches the pad off.
- **For computers:** `HangarCradlePeripheral` (state, ship, size, release, on and off) and the clamp's events `vr_docked` and `vr_undocked`.
- **One way of docking:** the Docking Clamp's docking and release moved into `station/DockedShip`, which both blocks use; `station/DockHolder` is what both are.
- A vessel whose clamp or pad is broken keeps its number, name and log: the merged clamp fix moved into `DockedShip` (`isLeaving`, `holdsCloser`), so it holds for both.
- Art made in code (`tools/art/plates/make_plates.py`).
- Tests: `HangarRulesTest`, `HangarBayGameTests` (13, with a restart and a crash pair), `CCPeripheralGameTests.theHangarCradleIsAPeripheral`; seen to fail with `tools/fault.py` (36 faults).
- Client look: a hangar of 9 by 7 cradles aboard a ship, with sliding hatches wired to the pad by one comparator: shut and open, the pad empty, a shuttle coming in and parked, the goggles' lines (`~/Projects/reclaimer-audit/solo-1224/hangar/`).
- Mended on the way: `ShipWritesReadoutGameTests` waited for a write that was whole, which another batch's unsaved chunks can hold back for good; it now waits for the first write that names its ship.
- Known limits: a comparator's wire run along the pad's own edge switches the pad off, as any signal does; no Ponder scene yet.

**Decisions pending (for the owner; the drafts stand until answered):**
- The name "Hangar Cradle".
- The price: 9 cradles for 40 metallic, 30 silicate, 10 ice and 60 carbon dust, 1 motor and 4 plates, after 60 seconds, at Starship.
- The look: an andesite deck, brass rails with rubber on top, a hazard curb round the pad, one lamp a cradle.
- Sizes and speeds: pads to 16 a side; taken within 4 blocks, below 2 blocks a second, within 15 degrees; drawn in at 1.5 and pushed off at 1 block a second; a key held 5 ticks lets go.
- A redstone signal switches the pad off, where it tells a Docking Clamp to dock: a pad then works with no wiring.
- A parked ship's Helms do not fly the carrier, where those of a ship at a clamp do.
- A broken cradle, any of the pad, lets the ship go.
- The CC names, and that the pad tells the clamp's two events.
