# The display API

Every computer, turtle and pocket computer has a global `display` (no block beside it): a program draws on the displays its computer can reach, each a scene of named layers of named objects, through one set of calls whatever the display is. A program asks a display what it can draw (`getCapabilities()`) instead of naming its kind. In this update the only display is `"world"`: the world as the player the computer counts as sees it (as for `hud`: its placer, a turtle's hand placer, a pocket computer's holder), reached while that player is on the server and their core carries a HUD Link Mk II (an item in `#void_reclaimer:ar_links`). Only that player sees it. Nothing is drawn yet: the objects reach the player's client, and the renderer comes in a later update. Addons can add kinds of display (`display_target`, `docs/design/extension-points.md`).

- `display.list()`: the names of the displays this computer can reach now, as a list: `{ "world" }` with a Mk II, `{}` without
- `display.get(name)`: a handle on the display, or `nil` and `"no_display"` when this computer reaches none by that name

A handle keeps working once got: if the display can no longer be reached (the Mk II left the core), each change says why. Every handle has the same core:

- `getType()`: its kind, as its `display_target` id: `"void_reclaimer:world"`
- `getCapabilities()`: `{ dimensions, kinds, frames, units, events, public }`; the world's: `dimensions = 3`, `kinds = { "box", "sphere", "cylinder", "line", "arrow", "text", "mesh", "block", "item" }`, `frames = { "world", "body", "head", "vessel" }`, `units = { "blocks" }`, `events = {}` (none yet), `public = false`
- `getSize()`: its size, or `nil` where it has none: the world's is `nil`
- `getLimits()`: the world's: `{ objects, triangles, layers, rate, distance }`
- `setLayer(name[, options])`: makes the layer, or changes the options given; options left out keep their values (a new layer: in the world, at 0, 0, 0, unturned, scale 1, shown). `frame`: `"world"` (`x, y, z` world coordinates), `"body"` (an offset from the player, turning with the body's yaw), `"head"` (an offset that turns with the look) or `"vessel"` (`vessel`, a vessel's `id` as the Vessel Sensor gives it, by default the vessel the computer is on; `vessel = false` goes back to that; `x, y, z` in the vessel's blocks). `yaw`, `pitch`, `roll` in degrees, `scale`, `shown` (`false` hides the layer and keeps it). `keepPlace`, `keepTurn`, `keepWorld` (booleans, false): when the call moves an existing layer to another frame (another word, `"body"` to `"head"`, another vessel), the layer stays where it is in the world (`keepPlace`), keeps how it is turned in the world (`keepTurn`) or both (`keepWorld`), worked out from where the player's body, head or the vessel is at that moment; a place or turn the call gives wins, field by field; with no frame change, or on a layer the call makes, a keep does nothing, and without one a frame change keeps the layer's numbers, read in the new frame. Its scale is kept. `false` and `"unsupported"` (a frame the display does not list), `"no_vessel"` (a vessel's frame on a computer on no vessel, or a keep whose old or new vessel is not in the player's world), `"too_many_groups"`, `"bad_group"` (an option of the wrong type, a place past 30,000,000, a scale not above 0 or past 512), `"unnamed"`, `"bad_name"` (over 32 characters)
- `put(layer, id, object)`: puts the object in the layer, or in place of the one of that id. `"unsupported"` (a `kind` the display does not list), `"no_such_group"`, `"full"`, `"too_many_triangles"`, `"bad_shape"`, `"unnamed"`, `"bad_name"`
- `remove(layer, id)`: takes the object out of the layer; `"no_such_group"`, `"no_such_shape"`
- `removeLayer(name)`: takes the layer away with its objects; `"no_such_group"`
- `clear()`: takes everything this computer drew on the display away

Each change gives `true`, or `false` and why, as `hud`'s do; with no player the why is `"no_player"`, `"player_offline"` or `"no_mk2"` (a Mk I counts for `hud`, not here), and `"unsupported"` comes first, before the display is asked. An object keeps its `layer, id` through every change. The world's objects go when the computer stops, reboots, unloads or breaks, when it stops counting as the player's, when the Mk II leaves the core and when the player leaves; never saved. A layer in the world's frame is drawn in whatever world the player is in. Each computer may keep 256 objects (`cc.arShapes`), 8,192 triangles (`cc.arTriangles`: a box, line or block counts 12, an arrow 24, a cylinder 64, a sphere 192, text or an item 2, a mesh its own) and 64 layers (`cc.arGroups`), and make 20 changes a second (`cc.arRate`, counted over the server's last 20 ticks, refused ones too but not `"unsupported"`; `clear()` is never counted). Objects farther than 512 blocks from the player are not drawn (`cc.arDistance`). An object already there can always change into one no bigger.

A world object is a table: `kind` and its own fields, places in its layer's frame; a field left out takes its default (places 0, sizes 1).
- `box`: centre `x, y, z`, `w, h, d`. `sphere`: `r`. `cylinder`: `r, h`, standing along its layer's up.
- `line` and `arrow`: from `x, y, z` to `x2, y2, z2`, `width` (0.1); an arrow's head is at the far end.
- `text`: `text` (1 to 64 characters, drawn plain), `size` (0.5 blocks tall), facing the viewer.
- `mesh`: `triangles`, a list of nine numbers a triangle (its corners' `x, y, z`).
- `block`: a ghost block, `id` (such as `"minecraft:oak_stairs"`) and `state` (`{ facing = "north", half = "top" }`). `item`: a ghost item, `id` and `size` (0.5).
- Every kind: `colour` (`0xRRGGBB`, `"#RRGGBB"` or a dye name; white), `alpha` (0 to 1: 0.5 for a block or item, else 1), `through` (drawn through blocks; false: hidden behind them) and `interact` (false; its events come in a later update).

Sizes, radii, widths, text and item sizes and a layer's scale are above 0 and at most 512; a field of the wrong type, no `kind`, an alpha outside 0 to 1 or text past 64 characters is `"bad_shape"`, not cut.

```lua
-- A green box round the docking port of the ship this computer is on, with a label over it
local world, why = display.get("world")
if not world then print("No AR: " .. why) return end
world.setLayer("port", { frame = "vessel", x = 4, y = 2, z = -6 })
world.put("port", "frame", { kind = "box", w = 3, h = 3, d = 1, colour = "lime", alpha = 0.4 })
local ok, why = world.put("port", "label", { kind = "text", y = 2.5, text = "Dock here" })
if not ok then print("AR: " .. why) end
-- Docked: the marker follows the body from here on, without a jump
world.setLayer("port", { frame = "body", keepWorld = true })
```
