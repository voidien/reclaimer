area: Ships and stations (Sable, Aeronautics, the ship layer)
reachable: unchecked

A formed Repair Bay stops holding its vessel while part of its frame is not loaded: `recheck` keeps the bay formed and its box on `UNLOADED`, but its tick (`RepairBayBlockEntity.serverTick`) ends the hold for any status but `FORMED`, so a vessel inside a big bay whose far edge unloads drifts free and is held again only once the frame is loaded and read. Found by the bay-hold review (crash plan PR 7). (`bay-hold-unloaded-frame`, 2026-12-19)
