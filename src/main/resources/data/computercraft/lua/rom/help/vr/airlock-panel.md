# Airlock Panel

Found on its block entity. It keeps all but one of its room's hull doors shut; a script asks it for a door as a hand on the panel does. A computer that opens a door itself is treated as a hand at that door: the panel shuts both, then opens the one asked for.

- `getDoorCount()`: how many doors its room has, touching doors counted as one; 0 if the room is no airlock
- `getOpenDoor()`: the door that stands open, counted from 1 (the nearest to the panel), or nil
- `getState()`: what its lamp shows: `"off"` (no airlock), `"ready"`, `"cycling"` or `"held"` (redstone holds a door open)
- `cycle()`: shuts the open door and opens the next one; false if it can't: no airlock, on its way already, or redstone holds a door
- `openDoor(door)`: opens that door once the others are shut; false if it can't, if it is the one open already, or if redstone holds it shut
