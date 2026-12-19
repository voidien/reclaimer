area: Ships and stations (Sable, Aeronautics, the ship layer)
reachable: unchecked
status: narrowing
checked: 2026-12-19

A Repair Bay lets its vessel go only on a pilot's keys or a script's axes at one of our Helms (`HelmBlockEntity.flyingAsked`): a vessel flown by Create Propulsion or Aeronautics controls, or by redstone alone, can never be let go by thrust, and stays held while it is the only one inside. Found by the bay-hold review (crash plan PR 7); PR 8's work done or PR 10's CC `stop` would give another way out. Narrowed by reading the code (2026-12-19, `bay-hold-no-helm-narrow`): such a vessel has three ways out now, as any vessel does: its work done (`RepairBayBlockEntity.workDone` lets go whatever flies it, crash plan PR 8), a computer's `stop()` (PR 10, `RepairBayPeripheral.stop`), and a broken frame (a bay no longer formed ends its hold, `endHold`). Left: a vessel with no Helm whose work cannot finish (short of a block, dust or energy, or a part that can't be made from items) and no computer at the bay is let go only by breaking a frame block; thrust from another mod's controls still never counts. (`bay-hold-no-helm`, 2026-12-19)
