area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-26
reachable: unchecked

**A big hangar pad laid on powered Wired Plates may cost time every tick.** Read in the code, not measured. Each cradle keeps its own answer to "what is parked here" for power (`HangarCradleBlockEntity.parked`, 5 ticks), where the pipes share the first cell's, so an empty pad of 16 by 16 with a powered plate under each cradle walks the whole pad up to 256 times in those ticks: perhaps 2 ms a tick, by estimate. With a full vessel parked, each push asks every block of the vessel's that can be charged again. A pad fed by one cable has none of it. A likely fix: every cradle asks the first cell, and a vessel found full is not asked again in that tick. (`dock-power-big-pad-cost`, 2026-12-26)
