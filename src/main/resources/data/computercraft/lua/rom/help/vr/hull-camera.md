# Hull Camera

A small camera on any face of a vessel, station or rock, looking out from the face it sits on. Each has an id, a whole number unique in the world, given when it is placed and kept when its vessel is assembled or set down; a camera broken and placed again is a new one with a new id. Turn and zoom come later (the camera plan's `cam-turn`).

- `getId()`: its id, the number a Video Screen or Feed Card will name it by
- `getLabel()`: its name, or nil when it has none
- `setLabel(name)`: names it (an empty name clears it), as any rename of a block does; over 32 characters is an error; false when a datapack or addon refused it
- `getFacing()`: the way it looks, as a side's name (`up`, `north`, ...); aboard a vessel, in the vessel's own frame
- `getRange()`: how far it sees, in blocks: its own range, or the config's `hullCamera.cameraDefaultRange` (64) until one is set
- `setRange(blocks)`: sets how far it sees, kept between 1 and the config's `hullCamera.cameraRangeLimit` (96); returns the range it took
