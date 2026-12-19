## Repair Bay: the whole bill in CC (`bay-needs-cc`)
- New CC function on the Repair Bay, `getNeeds()`: everything the rest of the work on the held vessel wants against what is to hand now, or nil when the bay holds none. `vessel`; `items` (by item id) and `dust` (by kind), each `{need, have, short}`; `energy` `{need, have, short}` in Forge Energy (`fePerBlock` for every step left, against what the bay stores); the counts `ghosts`, `unloaded`, `notFromItems`, `cracks`, `stages` and `steps`; and `enough`. `getStatus`'s `lack` names only the first thing short, so a program can now fetch the lot at once. It reads the same `RepairWork.Bill` as `debug bay bill` (bay-bill, 7bcb70921).
- The table is built in `compat/cc/BayNeeds` (no CC class there, so a unit test builds it); `RepairBayPeripheral.getNeeds` hands it the bay's bill, `fePerBlock` and stored energy. Dust is rounded to four places (0.45, not a float's 0.44999998), and less than 0.0001 short counts as none.
- Docs: `docs/CC_PERIPHERALS.md`, the ROM help (`help vr/repair-bay`, the index by `tools/cc_wiki.py --rom`), and the bay-cc item of the plan in `docs/design/ships-and-stations.md`.
- Closes: n1219b-idea-bay-needs-cc
- Tests: `BayNeedsTest` (3: every item, dust kind and the energy with what is short; enough only when nothing is short; an unnamed vessel and nothing left). `BayBillGameTests.aHeldVesselsBillIsItsItemsDustAndEnergyAgainstWhatIsToHand` now also reads `getNeeds` on its held, energy-short bay: one plating had, the energy short by the steps' FE less what is stored, not enough.
- Faults (`tools/fault.py`, 4): an item short not clearing `enough`; the energy never short; the dust never short; the peripheral handing the bay's most FE instead of what it stores (the GameTest).
- Not seen in a client: a CC program reading `getNeeds` on a real computer (the GameTest calls the peripheral's method directly, as `BayCCGameTests` does); the help page was checked by `tools/cc_wiki.py --check`.
- Known issues: none.

## Decisions pending (for the owner)
- (n1219b-q-needs-shape) `getNeeds()`'s shape, taken as the safest default: its name; `items` and `dust` keyed by id, each `{need, have, short}`; `energy` counted for every step left though the bay is fed as it works; nil when the bay holds no vessel. API, so a question: Keep, or say what to change.
