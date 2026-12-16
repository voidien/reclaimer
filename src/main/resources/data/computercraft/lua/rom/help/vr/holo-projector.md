# Holo Projector

Lines count from 1. Writing text switches the projector to text and `setSource` to a readout: the last writer wins.

- `getLines()`: every line, as a list of strings
- `getLine(n)`: line `n`, or `""` past the last one
- `setLine(n, text[, color])`: writes one line (cut at 48 characters); `true`, or `false, "no_such_line"`
- `setLines({ ... })`: replaces all the text; long entries wrap on to the next lines
- `clear()`: removes all the text
- `setColor(color)`: colour of lines that have none of their own: `0xRRGGBB`, `"#RRGGBB"` or a dye name such as `"cyan"`
- `getScale()` / `setScale(x)`: size of the picture, 0.25 to 4 (held to that range)
- `getHeight()` / `setHeight(x)`: blocks above the projector, 0 to 4 (held to that range)
- `setBillboard(on)`: whether the picture turns to face the viewer
- `setModel(id)`: shows a GeckoLib model, turning slowly: `"entity/mining_probe"` means `geo/entity/mining_probe.geo.json` (a bare id means ours); `false` for a malformed id. A client without that model shows "NO MODEL"
- `setBody()`: shows each viewer their own body
- `getModel()`: the model shown, or nil
- `setShip()`: shows a miniature of the ship the projector stands on, or else the nearest within 64 blocks
- `setMap()`: shows a top-down map of the blocks around the projector, with dust, bodies and ships
- `setNetworkMap()`: shows a map of this dimension's relays and what the lit ones reach, zoomed out to show them all
- `setContactMap()`: shows a map of what a Vessel Sensor sees: its reach and the vessels in it, those holding others at their Docking Clamps in green. It reads the sensor `pin` points at, or else the nearest, and each picture takes one scan's energy from it; unpowered, the reach goes dark and no vessel is drawn. It needs no computer to keep going
- `getMode()`: `"text"`, `"readout"`, `"model"`, `"body"`, `"globe"`, `"ship"` or `"map"`, or an addon's mode by its whole id (`"addon:radar"`)
- `getModes()`: every mode the projector can show, by the names `getMode()` gives, sorted
- `setMode(mode[, subject])`: shows a registered mode from now on (a bare id means ours), an addon's too: `setMode("addon:radar", "east")` hands `"east"` to that mode as its setting (256 characters at most). Ours are set up as their own functions set them: `"model"` needs a model id, `"globe"` a globe's name, `"map"` takes `"network"`, `"contacts"` or nothing, the others no subject; `"scene"` draws what computers put on it through the `display` API ("A Holo Projector as a display"). `true`, or `false` and why: `"unknown_mode"`, `"bad_subject"`, `"unknown_globe"`
- `getSource()`: the chosen readout kind's id
- `setSource(id)`: shows a readout from now on (a bare id means ours); `true`, or `false, "unknown_source"`
- `getSources()`: every readout kind's id, sorted
- `pin(x, y, z)`: pins the readout to the block at that offset from the projector: a kind that reads the nearest such block (`helm`, `thruster`, `backup_core` and the other machines) reads that one only and shows nothing while it is not there, and `device` reads it in place of the projector's neighbours; kept through every change of readout until `unpin()`. `true`, or `false, "out_of_reach"` for the projector itself or a block further than `holo.sourceRange` (8)
- `unpin()`: back to the nearest block of the kind
- `getPin()`: `x, y, z`: the offset the readout is pinned to, or nil
- `getSize()`: `8, 48`: how many lines and characters fit
