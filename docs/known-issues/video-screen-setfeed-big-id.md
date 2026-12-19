area: Ships and stations (Sable, Aeronautics, the ship layer)
status: answered
waits: none: the owner kept it as built (row n1217d-camscreen-cc-setfeed, Keep)
checked: 2026-12-18

The Video Screen's CC `setFeed(id)` reads its argument as an int, which CC truncates through a long, so `setFeed(2^32 + 5)` shows camera 5 and `setFeed(3e9)` clears the screen with no error. Likely fix: a Lua error outside 0 to `Integer.MAX_VALUE`; the CC surface is the owner's call (row `n1217d-camscreen-cc-setfeed`). (`cam-screen` review, 2026-12-17)
