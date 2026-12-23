area: Body (`body/`, rendering, G-force, wear)
checked: 2026-12-22
reachable: unchecked

A Lifter's move writes the player, every loaded vessel and the one chunk the block is in, but not the other chunks. What the player moved by hand between the inventory (or a vessel's chest) and a chest in another chunk in the seconds before is then on one side of the disk only: taken out of that chest, a crash gives it twice; put in, a crash loses it. The game writes a changed chunk within about ten seconds, so the crash has to come in that time. Everything else that saves a player at once (`Links.saveNow`) has the same gap. Found by a review reading the code, not reproduced. (`lifter-pack`, 2026-12-22)
