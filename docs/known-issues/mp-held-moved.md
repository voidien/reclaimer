area: Held bodies, gravity and Mag Boots (`space/hold`, gravity fields)

`debug hold` holds a body with no floor under it without end, and past Sable's 320-block tracking range (`sub_level_tracking_range`) its client lets go (`Holds.lost`) while the server keeps the hold: the client floats free and the server carries a copy the others see on the ship. Only `debug hold` takes a held body that far (a field reaches at most 256 blocks, `GravityFields.MOST_REACH`), or a field near the end of a very long ship. (mp-held-moved, 2026-12-11) (`mp-held-moved`, 2026-12-11)
