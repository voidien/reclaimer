area: Ships and stations (Sable, Aeronautics, the ship layer)
reachable: unchecked

A Repair Bay lets a vessel go when its work is done only if it did some work on it this hold (`BayWork`, n1218k-q-bay-work-done-rule), and neither the vessels let go nor the work done is saved: a vessel repaired and let go that is still wholly inside when the level reloads is held again with nothing left to repair, and stays held until its flyer thrusts (one with none of our Helms aboard, for good while alone inside: `bay-hold-no-helm`). Found while building crash plan PR 8 (bay-work); PR 10's CC `stop` would give a way out. (`bay-work-repaired-held-after-reload`, 2026-12-19)
