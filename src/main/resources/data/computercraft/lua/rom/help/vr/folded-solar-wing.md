# Folded Solar Wing

Every Solar Panel function reads it too, for all its sheets together: `getGeneration()` is 0 until it is all the way out.

- `isOpen()`: whether it is out, or on its way out
- `getOpenness()`: how far out it is now, 0 folded to 1 all the way
- `setOpen(open)`: unfolds (`true`) or folds (`false`) it and the wings beside it that open the same way; an error naming what is in its own way when it has no room
- `hasRoom()`: whether it has the room to unfold; `true` when it is out
- `getWings()`: how many wings move as one with it, itself among them
