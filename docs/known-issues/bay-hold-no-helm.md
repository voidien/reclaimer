area: Ships and stations (Sable, Aeronautics, the ship layer)
reachable: unchecked

A Repair Bay lets its vessel go only on a pilot's keys or a script's axes at one of our Helms (`HelmBlockEntity.flyingAsked`): a vessel flown by Create Propulsion or Aeronautics controls, or by redstone alone, can never be let go by thrust, and stays held while it is the only one inside. Found by the bay-hold review (crash plan PR 7); PR 8's work done or PR 10's CC `stop` would give another way out. (`bay-hold-no-helm`, 2026-12-19)
