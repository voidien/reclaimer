area: Ships and stations (Sable, Aeronautics, the ship layer)
reachable: unchecked

A bay-held vessel counts as joined (`Jumps.joined` asks `BayHolds.isHeld`), but right after a reload the orbit catch-up (`ShipCatchUp`, its `Jumps.joined` flag) can decide before the bay has judged its first tick, so the hold list is still empty: a held vessel near a black hole may be flown along its fall by the catch-up and crash into the bay's frame. Found by the bay-hold review (crash plan PR 7). (`bay-hold-joined-after-reload`, 2026-12-19)
