area: Ships and stations (Sable, Aeronautics, the ship layer)
reachable: unchecked
status: narrowing
checked: 2026-12-22

A Repair Bay lets its vessel go only on a pilot's keys or a script's axes at one of our Helms (`HelmBlockEntity.flyingAsked`): a vessel flown by Create Propulsion or Aeronautics controls, or by redstone alone, can never be let go by thrust, and stays held while it is the only one inside. Found by the bay-hold review (crash plan PR 7); PR 8's work done or PR 10's CC `stop` would give another way out. Narrowed by reading the code (2026-12-19, `bay-hold-no-helm-narrow`): such a vessel has three ways out now, as any vessel does: its work done (`RepairBayBlockEntity.workDone` lets go whatever flies it, crash plan PR 8), a computer's `stop()` (PR 10, `RepairBayPeripheral.stop`), and a broken frame (a bay no longer formed ends its hold, `endHold`). Since `bay-let-go` (2026-12-22) the bay's screen has a Let go button that frees any held vessel, and the bay says so for one with no Helm. Left: thrust from another mod's controls, or by redstone, still never lets a vessel go by itself. (`bay-hold-no-helm`, 2026-12-19)
