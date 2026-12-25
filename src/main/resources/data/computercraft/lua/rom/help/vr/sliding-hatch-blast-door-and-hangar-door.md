# Sliding Hatch, Blast Door and Hangar Door

A plain block, found through the peripheral capability; a Blast Door joins only Blast Doors and a Hangar Door only its own kind, and the type of all three is `void_reclaimer:sliding_hatch`. A Hangar Door clears its whole opening too, whichever way it folds. Every call moves the whole door the hatch is part of (touching hatches across the same axis that slide the same way, up to 16 x 16). A computer can open it partway and set its speed; a redstone signal at any block of the door holds it fully open, and a script can't move it then.

- `isOpen()`: whether the door is open at all, partway or more
- `open()`, `close()`, `toggle()`: moves it fully open or shut; false if it was so already or redstone holds it
- `isPowered()`: whether a redstone signal at any of its blocks holds it open
- `getOpenness()`: how far open it is going, from 0 shut to 1 open
- `setOpenness(openness)`: sends it partway; the blocks its panels clear let things through, a whole block at a time from the side away from the wall. False if it is there already or redstone holds it
- `isMoving()`: whether its panels are still on their way
- `getSpeed()`, `setSpeed(speed)`: its speed as a share of the usual, from 0.25 to 4, kept with the door; `setSpeed` returns what it was set to
- `getSize()`: `{blocks, travel}`: how many hatches the door joins, and how many blocks its panels slide to clear it
