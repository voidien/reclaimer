# Hull Camera

A small camera on any face of a vessel, station or rock, looking out from the face it sits on. Each has an id, a whole number unique in the world, given when it is placed and kept when its vessel is assembled or set down; a camera broken and placed again is a new one with a new id. A computer turns it up to 60 degrees each way from the way it faces and zooms it 1x to 4x; the camera keeps what it was set to, and each player's picture turns there at 30 degrees a second.

- `getId()`: its id, the number a Video Screen or Feed Card will name it by, and a program's `feed` on the `display` API ("The `display` API": `{ kind = "feed", camera = id }` on the `"world"` or `"hud"` display)
- `getLabel()`: its name, or nil when it has none
- `setLabel(name)`: names it (an empty name clears it), as any rename of a block does; over 32 characters is an error; false when a datapack or addon refused it
- `getFacing()`: the way it looks, as a side's name (`up`, `north`, ...); aboard a vessel, in the vessel's own frame
- `getRange()`: how far it sees, in blocks: its own range, or the config's `hullCamera.cameraDefaultRange` (64) until one is set
- `setRange(blocks)`: sets how far it sees, kept between 1 and the config's `hullCamera.cameraRangeLimit` (96); returns the range it took
- `turn(yaw, pitch)`: turns it `yaw` degrees right of the way it faces (left below 0) and `pitch` up (down below 0), each kept between -60 and 60, as its picture sees right and up (aboard a vessel, with the vessel); returns the yaw and pitch it took
- `getTurn()`: the yaw and pitch it was last turned to (0, 0 until turned): what it was set to, which a picture may still be turning toward
- `setZoom(zoom)`: sets its zoom, kept between 1 (its whole view) and 4 (a quarter of it across); returns the zoom it took
- `getZoom()`: its zoom, 1 until set
