# Spawn and travel

Read-only.

- Backup Core: `getName()`; its name
- : `getOwner()`; the owner's name (or UUID), nil before anyone placed it
- : `getCharges()`, `getMaxCharges()`; respawn charges stored, and the most it holds
- : `getSunProgress()`; sunlight's progress toward the next charge, 0 to 1
- : `isListed()`; whether it is on its owner's list, the cores the death screen offers: false while it waits for a slot, before anyone placed it and while its owner is offline
- : `isWaiting()`, `getWaitingPlace()`; whether it waits for a slot, and its place in that line counting from 1 (0 when it is not waiting)
- Tether Anchor: `getTethered()`; names of the players clipped to it
- Atmospheric Portal Frame: `getPortal()`; nil if this block is not part of a closed frame, else `{ lit, width, height, axis }` (interior size; axis `"x"` or `"z"`)

The Tether Anchor and the portal frame have no block entity, so they are attached through CC's block capability; the
functions are the same to a computer.
