# Uplink Seat

Read-only: a link needs a player to take it.

- `getSeatId()`: the seat's id, which it keeps for good
- `getRange()`: how far the seat reaches now, in blocks
- `isOccupied()`: whether a player is linked from this seat
- `getOccupant()`: that player's name, or `""`
- `getFacing()`: the way it faces, as a side's name (`north`, `east`, `south`, `west`); aboard a vessel, in the vessel's own frame
- `isShielded()`: whether it has an Ion Shield Upgrade
