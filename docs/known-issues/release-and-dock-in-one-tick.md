area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-26
reachable: unchecked

**Letting a ship go and docking the same one again in one tick can crash the server, inside Sable.** Seen in a GameTest on 2026-12-26 that called `release()` and `dock()` in one tick: "Sub-level assembly attempted inside plot of already removed sub-level", from Sable's look for split ships (`SubLevelHeatMapManager.split`) in the tick after. It was so before pipes filled a docked vessel. Ways in, from reading the code and not tried in play: two powered clamps on one hull, when one loses its power as they look, which every clamp does in the same tick of five; a computer that calls `release()` and `dock()` in one tick (`parallel.waitForAll`). A likely fix, its own PR: `DockedShip.take` turns away a ship that was let go within the last few ticks. (`release-and-dock-in-one-tick`, 2026-12-26)
