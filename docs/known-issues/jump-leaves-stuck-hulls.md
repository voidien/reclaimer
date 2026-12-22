area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-22

A jump takes along what Simulated's swivel bearing, rope, spring or docking connector joins (`ship/jump/JoinedHulls`), but not a hull joined some other way: by a Create sticker or by a launched plunger, whose joints Sable's `getConnectedChain` does not list. The joint is then stretched over the whole jump. Found by reading the code, not reproduced (`jump-moves-chain`, 2026-12-22). (`jump-leaves-stuck-hulls`, 2026-12-22)
