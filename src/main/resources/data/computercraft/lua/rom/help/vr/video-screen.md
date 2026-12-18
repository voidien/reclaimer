# Video Screen

A plain screen that shows a Hull Camera's picture. Screens placed side by side in one plane, facing the same way, join into one screen up to 8 wide by 6 high, as CC monitors do, and the joined screen shows one camera, its feed; any screen of it answers for all of it. A linked Feed Card used on it sets the feed too. It shows the camera's live picture, its SENSOR picture, or the camera's number or NO FEED when it has neither. A program draws text, boxes, lines and gauges over the picture through the `display` API: "A Video Screen as a display".

- `getFeed()`: the id of the camera the joined screen shows, or nil when it shows none
- `setFeed(id)`: sets the camera the joined screen shows, by its id; nil, 0 or below clears it. The camera need not be loaded
- `getCameras()`: the Hull Cameras loaded now in the screen's dimension, by id: a list of tables `{id=, label=, x=, y=, z=}`, `label` nil when it has none and `x`, `y`, `z` the block the camera is in in the world (aboard a vessel, where the vessel holds it now). A camera with no id yet (set by a command) is left out
