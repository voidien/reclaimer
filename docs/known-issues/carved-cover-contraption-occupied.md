area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-23

A carved block or a covered Cover Frame that rides a Create contraption (a bearing, a piston, a gantry) and has no room where the contraption stops loses what it holds: Create drops such a block with `Block.dropResources` and no block entity, so a Carved Block drops with no pieces (and an item with none can't be put down) and a Cover Frame drops bare, its cover gone. Every block that keeps data in a block entity loses it there, Create's own too. Where there is room, both stand as they left (`CarvedBlockGameTests.aBearingTurnsThePiecesWithTheBlock`). A fix would hand the contraption's saved data to that one call in a mixin.
