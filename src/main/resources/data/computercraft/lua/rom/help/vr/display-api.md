# The display API

Every computer, turtle and pocket computer has a global `display` (no block beside it): a program draws on the displays its computer can reach, each a scene of named layers of named objects, through one set of calls whatever the display is. A program asks a display what it can draw (`getCapabilities()`) instead of naming its kind. In this update there are two private displays, each seen only by the player the computer counts as (see "Who placed a computer": its placer, a turtle's hand placer, a pocket computer's holder), while that player is on the server: `"world"`, the world as that player sees it, while their core carries a HUD Link Mk II (an item in `#void_reclaimer:ar_links`; nothing is drawn yet: the objects reach the player's client, and the renderer comes in a later update), and `"hud"`, the computer's own panel on the player's HUD, while their core carries any HUD Link (see "The `hud` display" below). Every Holo Projector and Video Screen on a side of the computer is a public display ("A Holo Projector as a display", "A Video Screen as a display"), and so is every monitor attached to it ("Monitors", below). Addons can add kinds of display (`display_target`, `docs/design/extension-points.md`).

- `display.list()`: the names of the displays this computer can reach now, as a list: `{ "world", "hud" }` with a Mk II, `{ "hud" }` with a Mk I, `{}` without a Link, then each attached monitor by its peripheral name (`{ "hud", "right", "monitor_3" }`; "Monitors", below)
- `display.get(name)`: a handle on the display, or `nil` and `"no_display"` when this computer reaches none by that name; for `"world"` or `"hud"` out of reach, a third value says why: `"no_player"`, `"player_offline"`, `"no_mk2"` (the world) or `"no_link"` (the HUD)

A handle keeps working once got: if the display can no longer be reached (the Mk II left the core), each change says why. Every handle has the same core:

- `getType()`: its kind, as its `display_target` id: `"void_reclaimer:world"`, `"void_reclaimer:hud"`, `"void_reclaimer:holo_projector"`, `"void_reclaimer:video_screen"`
- `getCapabilities()`: `{ dimensions, kinds, frames, units, events, public }`; the world's: `dimensions = 3`, `kinds = { "box", "sphere", "cylinder", "line", "arrow", "text", "mesh", "block", "item", "feed" }`, `frames = { "world", "body", "head", "vessel" }`, `units = { "blocks" }`, `events = { "display_look", "display_click" }`, `public = false`
- `getSize()`: its size, or `nil` where it has none: the world's is `nil`, the HUD's `{ rows, gauges }`
- `getLimits()`: the world's: `{ objects, triangles, layers, rate, distance }`; the HUD's below
- `setLayer(name[, options])`: makes the layer, or changes the options given; options left out keep their values (a new layer: in the world, at 0, 0, 0, unturned, scale 1, shown). `frame`: `"world"` (`x, y, z` world coordinates), `"body"` (an offset from the player, turning with the body's yaw), `"head"` (an offset that turns with the look) or `"vessel"` (`vessel`, a vessel's `id` as the Vessel Sensor gives it, by default the vessel the computer is on; `vessel = false` goes back to that; `x, y, z` in the vessel's blocks). `yaw`, `pitch`, `roll` in degrees, `scale`, `shown` (`false` hides the layer and keeps it). `keepPlace`, `keepTurn`, `keepWorld` (booleans, false): when the call moves an existing layer to another frame (another word, `"body"` to `"head"`, another vessel), the layer stays where it is in the world (`keepPlace`), keeps how it is turned in the world (`keepTurn`) or both (`keepWorld`), worked out from where the player's body, head or the vessel is at that moment; a place or turn the call gives wins, field by field; with no frame change, or on a layer the call makes, a keep does nothing, and without one a frame change keeps the layer's numbers, read in the new frame. Its scale is kept. `false` and `"unsupported"` (a frame the display does not list), `"no_vessel"` (a vessel's frame on a computer on no vessel, or a keep whose old or new vessel is not in the player's world), `"too_many_layers"`, `"bad_layer"` (an option of the wrong type, a place past 30,000,000, a scale not above 0 or past 512), `"unnamed"`, `"bad_name"` (over 32 characters)
- `put(layer, id, object)`: puts the object in the layer, or in place of the one of that id. `"unsupported"` (a `kind` the display does not list), `"no_such_layer"`, `"full"`, `"too_many_triangles"`, `"bad_object"`, `"unnamed"`, `"bad_name"`
- `putAll(layer, objects)`: puts every object of `objects`, a table of id to object table (`{ fuel = { ... }, status = { ... } }`), in the layer as one `put` each would, but as one change toward the rate and checked whole: `true`, or `false`, why and the first refused id in id order, with nothing changed (`false, "taken", "zz"`). An empty table is `true` and counts nothing. More objects than the display keeps in one call (the world's `objects`, the HUD's `layers`) is `false, "too_many_objects"`, and an `"unsupported"` kind is `false, "unsupported", id`: neither counted. A key that is not a string or a value that is not a table is an error. One change, checked whole, nothing changed on a refusal and no id on a refusal of the whole call (`"too_fast"`, a reach's word) hold for the built-in displays (`"world"`, `"hud"`); an addon's display may put each object as its own `put` until it says otherwise (`DisplayTarget.putAll`)
- `remove(layer, id)`: takes the object out of the layer; `"no_such_layer"`, `"no_such_object"`
- `removeLayer(name)`: takes the layer away with its objects; `"no_such_layer"`
- `clear()`: takes everything this computer drew on the display away

Each change gives `true`, or `false` and why; with no player the why is `"no_player"`, `"player_offline"`, or `"no_mk2"` for the world (a Mk I counts for the HUD, not the world) and `"no_link"` for the HUD, and `"unsupported"` comes first, before the display is asked. An object keeps its `layer, id` through every change. The world's objects go when the computer stops, reboots, unloads or breaks, when it stops counting as the player's, when the Mk II leaves the core and when the player leaves; never saved. A layer in the world's frame is drawn in whatever world the player is in. Each computer may keep 256 objects (`cc.arShapes`), 8,192 triangles (`cc.arTriangles`: a box, line or block counts 12, an arrow 24, a cylinder 64, a sphere 192, text, an item or a feed 2, a mesh its own) and 64 layers (`cc.arGroups`), and make 20 changes a second (`cc.arRate`, counted over the server's last 20 ticks, refused ones too but not `"unsupported"`; `clear()` is never counted). Objects farther than 512 blocks from the player are not drawn (`cc.arDistance`). An object already there can always change into one no bigger.

A world object is a table: `kind` and its own fields, places in its layer's frame; a field left out takes its default (places 0, sizes 1).
- `box`: centre `x, y, z`, `w, h, d`. `sphere`: `r`. `cylinder`: `r, h`, standing along its layer's up.
- `line` and `arrow`: from `x, y, z` to `x2, y2, z2`, `width` (0.1); an arrow's head is at the far end.
- `text`: `text` (1 to 64 characters, drawn plain), `size` (0.5 blocks tall), facing the viewer.
- `mesh`: `triangles`, a list of nine numbers a triangle (its corners' `x, y, z`).
- `block`: a ghost block, `id` (such as `"minecraft:oak_stairs"`) and `state` (`{ facing = "north", half = "top" }`). `item`: a ghost item, `id` and `size` (0.5).
- `feed`: a Hull Camera's picture on a flat panel: `camera` (the camera's id, as `getId()` gives it: a whole number from 1, needed), `w` (1.6 blocks wide; as high as the picture, 9 to 16 of its width), centred on `x, y, z` and standing in its layer's `x, y` plane. Its picture faces the layer's `-z`: seen the right way round looking along the layer's `+z`, as a head layer looks, so `{ kind = "feed", camera = 4, z = 2 }` in a `"head"` layer hangs two blocks ahead of the eyes; turn the layer (`yaw`) to face it elsewhere. Its back is dark. It is drawn as a Video Screen draws: the live picture while the camera is loaded on the player's game, within 32 blocks of them and in view, and among the 4 live feeds the player's game keeps (`cameraFeeds.liveFeeds`, shared with the screens, the nearest first); else the camera's SENSOR picture, tagged "SENSOR"; with neither, "CAMERA 4" on the dark panel. Any id may be named, a camera not loaded too; `colour` tints the picture, `alpha` fades it.
- Every kind: `colour` (`0xRRGGBB`, `"#RRGGBB"` or a dye name; white), `alpha` (0 to 1: 0.5 for a block or item, else 1), `through` (drawn through blocks; false: hidden behind them) and `interact` (false; true: the player can look at it and click it, below).

Sizes, radii, widths, text and item sizes, a feed's width and a layer's scale are above 0 and at most 512; a field of the wrong type, no `kind`, an alpha outside 0 to 1 or text past 64 characters is `"bad_object"`, not cut.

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

Look and click. An object put with `interact = true` hears the player it is drawn for. When that player's look lands on one (the nearest, if several; one that is not `through` only when no block is in front of it), the computer that drew it gets `display_look, "world", layer, id, player, x, y, z`: the player's name and where the look met the object, in its layer's frame (the layer's place, turn and scale undone). When the look moves to another object it gets another; when it leaves all of this computer's objects, `display_look, "world", nil, nil, player`. When the player presses use (right-click) while looking at one, `display_click, "world", layer, id, player, x, y, z`, and the click does nothing else in the world. Holding use down clicks again about four times a second, as vanilla's use key repeats, so a program that toggles something on a click should ignore a click that comes within a third of a second of the last one. Only the player the computer draws for counts, as far as objects are drawn (`cc.arDistance`); the server checks each look and click against what it knows, so a look is a few ticks late at most, and a few a second at most.

```lua
-- A button floating by the airlock: click it to cycle the doors
local world = display.get("world")
world.setLayer("ui", { x = 120, y = 64, z = -40 })
world.put("ui", "cycle", { kind = "box", w = 1, h = 0.5, d = 0.1, colour = "orange", interact = true })
while true do
  local _, name, layer, id, player = os.pullEvent("display_click")
  if name == "world" and id == "cycle" then redstone.setOutput("back", not redstone.getOutput("back")) end
end
```

## Mirroring a layer
`display.mirror(layer, { names })` shows a layer of one display on others too: the first name is the display that owns the layer (it must have made it), the rest are its mirrors. From then on every `setLayer`, `put`, `putAll`, `remove` and `removeLayer` of the layer on its own display reaches each mirror as well; a frame a mirror does not take is left out there (a projector's layer in the world: at its `x, y, z` in the world frame), and `keepPlace`, `keepTurn` and `keepWorld` move the owner's layer only.

- `display.mirror(layer, { names })`: `true`; a display already showing the layer is left as it is. `false, "no_such_layer"` when the first display has no such layer. A Lua error, naming the display, when a name reaches no display (monitors take no mirrors yet), a display has the other dimensions (a 3D layer on the HUD), the layer is private and the display public, the display already has its own layer of that name, or the display refuses the layer (a kind it does not draw, its limits, its rate): no new mirror is kept, nothing is left half shown
- `display.unmirror(layer[, { names }])`: ends the layer's mirrors on the displays named, or on every display, taking the layer off each: `true`, or `false`, why and the display that kept it (its own layer from then on)

A change through a mirror's own handle to the mirrored layer is `false, "mirrored"` (change it on its own display); a `removeLayer` there ends that mirror. A `clear()` of the owning display takes the layer off its mirrors too, and a `clear()` of a mirror ends the mirrors on it. When a mirror refuses a later change (its rate, a limit, a kind it does not draw), the owner keeps the change, the mirror ends and the layer leaves that display, and the call is a Lua error naming it. A display whose rate refuses that removal too (or a refused `mirror`'s roll-back) keeps the layer as its own, which the error says: the program can take it off there itself. A layer is private unless made with `public = true`, and a private layer never reaches a public display (a projector); a public one may reach a private one. A look or click on a mirrored object is the display's own event, naming the display the player looked at. A layer its own display let go by itself (the Mk II left the core, the projector was broken) is gone from its mirrors too at your next call on it, and `mirror` says `no_such_layer`: make it again first, with `public = true` if it had that. Mirrors are never saved: a reboot forgets them, as it forgets the layers.

```lua
-- One status layer on the projector on top, mirrored on the player's world view
local top = display.get("top")
top.setLayer("status", { public = true, y = 1 })
top.put("status", "fuel", { kind = "box", w = 0.2, h = 1, d = 0.2, colour = "lime" })
display.mirror("status", { "top", "world" })
top.put("status", "fuel", { kind = "box", w = 0.2, h = 0.5, d = 0.2, colour = "orange" }) -- both change
```

## A Holo Projector as a display
A Holo Projector on a side of the computer is a display named by that side, as `peripheral.getNames()` gives it (`"top"`, `"left"`, ...): `display.list()` lists it and `display.get("top")` gives its handle (one reached through a wired modem is not listed yet). Its scene is seen by everyone near, so it is public: a layer is made only with `public = true`, and a `setLayer` that would make or keep a private one is `false, "private"`. The projector's own functions and modes stay as they are: the scene is drawn only while its mode is `scene` (`setMode("scene")`); layers put in another mode are kept and drawn once it is.

- `getType()`: `"void_reclaimer:holo_projector"`
- `getCapabilities()`: `dimensions = 3`, `kinds = { "box", "sphere", "cylinder", "line", "arrow", "text", "feed" }`, `frames = { "projector" }`, `units = { "blocks" }`, `events = {}`, `public = true`
- `getSize()`: `{ x = 4, y = 4, z = 4, scale }`: the box a scene is meant for, in the projector's blocks, and the projector's scale; `nil` once the projector has left the computer's side
- `getLimits()`: `{ objects, triangles, layers, rate }`, the world's numbers (`cc.arShapes`, `cc.arTriangles`, `cc.arGroups`, `cc.arRate`): objects, triangles and layers for each computer on each projector, the rate for each computer over all its projectors

A layer's frame is `"projector"` (the only one; any other is `"unsupported"`): its `x, y, z` are blocks from the top of the projector's beam (`setHeight`), turned with the block's facing and grown with `setScale`. `yaw`, `pitch`, `roll`, `scale` and `shown` are the world's. The scene is never saved: it goes when the computer stops or reboots, when the projector leaves its side or unloads, and with `clear()`; a program redraws it.

A `feed` (a Hull Camera's picture, as on the world) is shown only from a camera on the projector's own vessel (the ship or station grid it is built into), since everyone near sees it: `put` or `putAll` of one is `false, "no_vessel"` on a projector in the plain world and `false, "not_aboard"` for a camera on another vessel, in the plain world or not loaded (two cameras of one id, a copy: each must be aboard). A feed already put whose camera leaves the vessel (broken, unloaded, split off) shows "CAMERA n" on its dark panel until it is back. It counts toward the player's live feeds as a Video Screen does.

```lua
local holo = display.get("top")
holo.setLayer("sign", { public = true, y = 1 })
holo.put("sign", "box", { kind = "box", w = 0.6, h = 0.6, d = 0.6, colour = "cyan", alpha = 0.6 })
holo.put("sign", "label", { kind = "text", text = "Dock 3", y = 0.8, size = 0.3 })
peripheral.wrap("top").setMode("scene")
```

## A Video Screen as a display
A Video Screen on a side of the computer is a display named by that side, as `peripheral.getNames()` gives it (`"top"`, `"left"`, ...): `display.list()` lists it and `display.get("top")` gives a handle on the whole joined screen it is part of, whichever of its screens the computer touches (one reached through a wired modem is not listed yet). Everyone near sees a screen, so it is public: a layer is made only with `public = true`, and a `setLayer` that would make or keep a private one is `false, "private"`, as on a projector. What a program draws lies over the screen's picture (its camera's live or SENSOR picture, or "NO FEED" or "CAMERA n"), never in place of it; the screen's own `getFeed` and `setFeed` stay as they are, and a `feed` object is `"unsupported"`: the screen already shows its own.

- `getType()`: `"void_reclaimer:video_screen"`
- `getCapabilities()`: `dimensions = 2`, `kinds = { "text", "rect", "line", "gauge" }`, `frames = { "screen" }`, `units = { "pixels", "0..1" }`, `events = {}`, `public = true`
- `getSize()`: `{ width, height, wide, high }`: the joined screen in pixels (32 to a screen each way: one screen is 32 by 32, the biggest, 8 by 6, 256 by 192) and in screens; `nil` once the screen has left the computer's side
- `getLimits()`: `{ objects, layers, rate }`, the world's numbers (`cc.arShapes`, `cc.arGroups`, `cc.arRate`): objects and layers for each computer on each joined screen, the rate for each computer over all its screens
- `setLayer(name, options)`: as above, with `public = true` needed to make a layer; `frame` (`"screen"`, the only one), `units` (`"pixels"`, the default, or `"0..1"`), `x, y` (the layer's offset, in its units), `shown`

Places count from the joined screen's top-left corner, x to the right and y down, as a monitor's cells do. In `"pixels"` a place or size is the screen's pixels, 32 to a screen; in `"0..1"` a place or size along x is a share of the joined screen's width and along y of its height (`x = 1` is its right edge), and a text's `size` and a line's `width` are shares of its height. Places and sizes are at most 1,024 either way, sizes above 0; what falls off the screen is cut away, a line's `width` is held to the joined screen's shorter side, and a text is drawn only where it starts on the screen and fits its height, cut at its right edge.
- `text`: `text` (1 to 64 characters; formatting codes are taken out) from its top-left corner `x, y`, `size` high (9 pixels, the font's own line, left out), in `colour` (white), on `background` (left out: none).
- `rect`: `x, y, w, h` (1 each left out), filled with `colour` (white), or only its edge, one pixel wide, with `fill = false`.
- `line`: from `x, y` to `x2, y2`, `width` wide (one pixel left out), in `colour` (white).
- `gauge`: a bar from `x, y`, `w` long and `h` high (9 pixels left out), filled by `value` (0 to 1, held to that range) in `colour` (lime) over `background` (grey), with `label` written over it in `textColour` (white).
- Every kind: `alpha` (0 to 1; 1). Colours as on the Holo Projector: `0xRRGGBB`, `"#RRGGBB"` or a dye name such as `"cyan"`.

A field of the wrong type, a place or size out of range, an alpha outside 0 to 1, or text empty or past 64 characters is `"bad_object"`; a field a kind does not know is left alone. Layers stack in the order they were made, objects in the order they were put (one put in place of another keeps its place), the computers in the order each first drew; every text is drawn over every shape. A computer may keep 256 objects (`cc.arShapes`) in 64 layers (`cc.arGroups`) on each joined screen and make 20 changes a second over all its screens (`cc.arRate`, refused ones too, `"unsupported"` not); at most 16 computers draw on one joined screen, and a 17th is `"full"`. The scene is never saved: it goes when the computer stops or reboots, when no screen of the joined screen is on its side any more, when the joined screen joins another screen or is cut (a screen broken or placed beside it), and with `clear()`; a program redraws it.

```lua
-- A docking board over the camera picture on the screen above this computer
local screen = display.get("top")
screen.setLayer("dock", { public = true, units = "0..1" })
screen.put("dock", "title", { kind = "text", text = "DOCK 3", x = 0.04, y = 0.05, size = 0.12, colour = "lime", background = "black" })
screen.put("dock", "aim", { kind = "rect", x = 0.4, y = 0.35, w = 0.2, h = 0.3, fill = false, colour = "orange" })
screen.put("dock", "fuel", { kind = "gauge", x = 0.04, y = 0.85, w = 0.5, h = 0.1, value = 0.72, label = "Fuel 72%" })
```

## The hud display
`display.get("hud")` draws on the computer's own panel on the HUD of the player it counts as, while their core carries a HUD Link (either Mk). Each computer gets its own panel on the right of the HUD, titled with its label (or "Computer #12"), its lines over its gauges, in row and slot order with gaps closed; the panels of several computers stack. `getCapabilities()` is `dimensions = 2`, `kinds = { "text", "gauge", "feed" }`, `frames = { "panel" }`, `units = { "rows" }`, `events = {}`, `public = false`. `getSize()` is `{ rows, gauges }` (16 and 8: `cc.hudLines`, `cc.hudGauges`). `getLimits()` is `{ rows, gauges, layers, rate, waypoints, mostWaypoints }`, and while the computer can draw `rowsUsed`, `gaugesUsed` and `waypointsUsed` over all its player's computers; `layers` is one for each row and gauge (24).

- `text`: a panel line: `text` (`""` left out; cut past 48 characters), `colour` (the HUD's own left out), at `row` (1 to 16).
- `gauge`: a bar: `label` (cut past 24), `value` (0 left out; held to 0 to 1), `colour`, at `slot` (1 to 8).
- `feed`: a Hull Camera's picture under the panel's gauges, as wide as the program area (at most 140 pixels) and 9 to 16 as high: `camera` (the camera's id, a whole number from 1, needed). One a panel: a second `feed` object of this computer is `"taken"`; it takes no row, slot or `y`, and counts toward no line or gauge. On the HUD it counts as watched wherever the camera is, so it goes live before any screen, among the player's 4 live feeds (`cameraFeeds.liveFeeds`); over them, or with the camera not loaded on the player's game, the SENSOR picture or "CAMERA n", as a Video Screen shows.
- Either may give `y` from 0 to 1 down the display in place of its `row` or `slot`: 0 is the first, 1 the last, between them the nearest (`y = 0.5` is row 9 of 16). Neither: the first. Both: `"bad_object"`.
- A row or slot past the display, or a `y` outside 0 to 1: `"no_such_line"` or `"no_such_gauge"`. A row (or slot) another object of this computer holds, in any layer, a hidden one too: `"taken"` (the earlier keeps it; `remove` it first). Every other kind is `"unsupported"`, never drawn as something else.
- All of one player's computers share 16 lines and 8 gauges (`cc.hudLines`, `cc.hudGauges`): a new line or gauge past that gives `"too_many_lines"` or `"too_many_gauges"`; an object already there can always change.
- A layer's options are `frame` (`"panel"`, the only one) and `shown`: `setLayer(name, { shown = false })` takes its lines and gauges off the HUD and keeps them; `shown = true` puts them back, refused whole with `"too_many_lines"` or `"too_many_gauges"` if they no longer fit. `removeLayer` takes a layer away; `clear` takes the computer's whole panel.
- A computer may make 10 changes a second (`cc.hudRate`), counted over the server's last 20 ticks, refused ones too but not `"unsupported"`; past it a change gives `"too_fast"` and nothing is drawn. `clear()` and the reads are never counted. A `putAll` is one change however many lines and gauges it puts, so a program can refresh its whole panel several times a second.
- Text is plain (formatting codes are taken out): lines at most 48 characters, labels 24, the title 32; the HUD cuts a longer one with "...". Colours as on the Holo Projector: `0xRRGGBB`, `"#RRGGBB"` or a dye name such as `"cyan"`.
- A panel is never saved: it goes, with the computer's layers, when its computer stops, reboots, unloads or breaks, when the computer stops counting as that player's, when the Link comes out and when the player leaves.

Waypoints are the player's saved data, not scene objects. A program's waypoints are the player's own saved waypoints, made by the computer (source `void_reclaimer:computer/<id>`): shown on the HUD, never a place a jump drive jumps to, counting toward the player's 32 (`jump.mostMarks`), and at most 16 over all the player's computers (`cc.hudWaypoints`). A program reads every waypoint of its player but changes and removes only its own computer's. The HUD's handle has:

- `addWaypoint(name, x, y, z[, colour])`: a waypoint in this computer's dimension, shown on the HUD, or this computer's own of that name moved (keeping its show switch). `false` and `"name_taken"` (the player's or another computer's), `"unnamed"`, `"bad_position"` (past 30,000,000 or not a number), `"too_many_waypoints"`, `"full"`
- `removeWaypoint(name)`: removes one this computer made; `"not_yours"`, `"no_such_waypoint"`
- `showWaypoint(name, shown)`: shows or hides one this computer made on the HUD; `"not_yours"`, `"no_such_waypoint"`
- `getWaypoints()`: every waypoint of the player: a list of `{ name, x, y, z, dimension, colour, shown, source, mine }`, `mine` for this computer's; or `nil` and why

```lua
-- A fuel panel and a waypoint at the depot
local h, no, why = display.get("hud")
if not h then print("No HUD: " .. (why or no)) return end
h.setLayer("reactor")
h.put("reactor", "state", { kind = "text", row = 1, text = "Reactor online" })
h.put("reactor", "cargo", { kind = "text", row = 2, text = "Cargo 3/8" })
h.put("reactor", "fuel", { kind = "gauge", slot = 1, label = "Fuel", value = 0.82, colour = "lime" })
h.addWaypoint("Depot", 120, 64, -340, "orange")
local ok, why = h.put("reactor", "dock", { kind = "text", row = 3, text = "Docked" })
if not ok then print("HUD: " .. why) end
```

## Moving a program off the old hud global
Until this update every computer also had a global `hud` that drew on the same panel. It is gone, with no stand-in: a program that still calls it stops with CC's own error, "attempt to index global 'hud' (a nil value)". Each old call and its `display` form (`h` is `display.get("hud")`, `layer` a layer made with `h.setLayer(layer)`, `id` a name the program picks for the line or gauge):

- `hud.isLinked()`: `display.get("hud")`: a handle, or `nil, "no_display", why` (`"no_player"`, `"player_offline"`, `"no_link"`)
- `hud.setLine(n, text[, colour])`: `h.put(layer, id, { kind = "text", row = n, text = text, colour = colour })`
- `hud.setLine(n, nil)`: `h.remove(layer, id)`
- `hud.setLines({ ... }[, colour])`: one `h.putAll(layer, { l01 = { kind = "text", row = 1, text = ... }, l02 = { ... }, ... })` with the same ids each time: it replaces the lines in place as one change, and is refused whole, keeping the old lines; only a list that shrinks needs an `h.remove(layer, id)` of each id past its end
- `hud.setGauge(n, label, value[, colour])`: `h.put(layer, id, { kind = "gauge", slot = n, label = label, value = value, colour = colour })`
- `hud.setGauge(n, nil)`: `h.remove(layer, id)`
- `hud.clear()`: `h.clear()`
- `hud.addWaypoint(name, x, y, z[, colour])`: `h.addWaypoint(name, x, y, z[, colour])`
- `hud.removeWaypoint(name)`: `h.removeWaypoint(name)`
- `hud.showWaypoint(name, shown)`: `h.showWaypoint(name, shown)`
- `hud.getWaypoints()`: `h.getWaypoints()`
- `hud.getLimits()`: `h.getLimits()`: `rows`, `rowsUsed` for `lines`, `linesUsed`; the rest by the same names, and `layers`. `hud.getLimits()` worked without a Link; `display.get("hud")` is nil without one, so the limits can't be read before a Link is fitted

## Monitors
CC: Tweaked's own Monitors and Advanced Monitors are displays too: `display.list()` names each one attached to the computer (beside it or on a wired network) by its peripheral name, after the displays above, and `display.get(name)` gives a handle with the same core. A file in the ROM's autorun (`/rom/autorun/void_reclaimer_display.lua`, with the module `vr.display`) adds them as the computer starts: it keeps each monitor's scene in Lua and draws it with the monitor's own `blit` after each change, sending only the rows the change altered (every row when the monitor's size changed and after `clear()`). `term`, `peripheral.wrap` and the monitor's own calls are left as they are, so a program that never calls `display` draws as it always has; one that does finds the monitor's cursor and colours where it left them, but its own text under the scene is drawn over at the next change. A monitor is public (anyone near sees it), so a layer must be made public to reach one.

- `getType()`: `"computercraft:monitor"`
- `getCapabilities()`: `dimensions = 2`, `kinds = { "text", "rect", "line", "gauge" }`, `frames = { "cells" }`, `units = { "cells", "0..1" }`, `events = { "display_click" }`, `public = true`
- `getSize()`: `{ width, height }` in cells now (after the monitor's own `setTextScale`), or `nil` once it is gone
- `getLimits()`: `{ objects = 256, layers = 64 }`, for each computer's scene on each monitor; no rate
- `setLayer(name, options)`: as above, with `public = true` needed to make a layer (`false, "private"` without it, and for `public = false` on one made public); `frame` (`"cells"` only), `units` (`"cells"`, the default, or `"0..1"`), `x, y` (the layer's offset, in its units), `shown`
- `putAll(layer, objects)`: as above: the batch is checked whole (an unsupported kind first, then each object in id order; one refused, nothing changes, `false`, why and its id), drawn once; more than 256 is `"too_many_objects"`

Places in `"cells"` count from `1, 1` at the top left, as `term.setCursorPos` does, and are cut down to whole cells; in `"0..1"` a place is the share of the monitor's width or height (`1` is the last cell) and a size the share of its cells, at least one. A place left out is the top left corner; sizes are 1. Places and sizes are at most 1,024 either way, and what falls off the monitor is not drawn.
- `text`: `text` (1 to 64 characters) from `x, y`, in `colour` (white), on `background` (left out: the cell keeps what is under it).
- `rect`: `x, y, w, h`, filled with `colour` (white), or only its edge with `fill = false`.
- `line`: from `x, y` to `x2, y2`, the cells it crosses in `colour` (white).
- `gauge`: a bar one cell tall from `x, y`, `w` long, filled by `value` (0 to 1, held to that range) in `colour` (lime) over `background` (gray), with `label` written over it in `textColour` (white).
- Colours are CC's sixteen: a number from `colours` (`colours.red`), its name or the dye's (`"lightBlue"`, `"light_blue"`, `"grey"`), and any other `0xRRGGBB` or `"#RRGGBB"` is drawn as the nearest colour of the monitor's palette. Unlike on `hud` and `world`, a number from `colours` is CC's colour here (`colours.red`, 16384, is red, where they read it as `0x004000`), and `"lightBlue"` and `"grey"` are names only here. A `circle`, `marker` or any 3D kind is `"unsupported"`.

Layers stack in the order they were made, objects in the order they were put (one put in place of another keeps its place); the ground is black. The refusals are the core's words (`"unsupported"`, `"bad_layer"`, `"bad_object"`, `"unnamed"`, `"bad_name"`, `"no_such_layer"`, `"no_such_object"`, `"full"`, `"too_many_layers"`), with `"private"` and `"detached"`: a change to a monitor no longer attached, or to one that goes away or re-forms while it is drawn, is refused and its scene is forgotten. A computer's scenes last until it stops or reboots; the monitor keeps the last picture drawn. Two computers drawing on one monitor each draw their own scene over the other's.

A touch is a `display_click`. When a player right-clicks a monitor, CC queues its own `monitor_touch` as always; when the touched cell shows an object this computer put on that monitor, a `display_click` is queued after it: `display_click, name, layer, id, player, x, y`, with the monitor's peripheral name, the layer and id of the object on that cell, `player` always `nil` (a monitor cannot know who touched it) and the cell. The object is the topmost on the cell, as drawn: the last layer made over earlier ones, the last object put over earlier ones; a hidden layer is not there to touch, and a `rect` with `fill = false` is only its edge. A touch on no object, or on a monitor this computer never drew on, is only the `monitor_touch`. One touch is one click, however many of the computer's programs and coroutines are waiting for events. A program waiting for `os.pullEvent("display_click")` hears it too.

```lua
-- A button: the monitor beside this computer turns its light on and off
local name = peripheral.getName(peripheral.find("monitor"))
local board = display.get(name)
board.setLayer("buttons", { public = true })
local on = false
local function button() board.put("buttons", "light", { kind = "text", x = 2, y = 2, text = on and "[ ON ]" or "[ OFF ]", colour = on and "lime" or "red" }) end
button()
while true do
  local _, touched, _, id = os.pullEvent("display_click")
  if touched == name and id == "light" then on = not on button() end
end
```

```lua
-- A status board on the monitor beside this computer
local name = peripheral.getName(peripheral.find("monitor"))
local board = display.get(name)
board.setLayer("status", { public = true })
board.put("status", "frame", { kind = "rect", w = 18, h = 5, colour = "blue", fill = false })
board.put("status", "title", { kind = "text", x = 3, y = 2, text = "Dust tank", colour = "yellow" })
board.put("status", "dust", { kind = "gauge", x = 3, y = 4, w = 14, value = 0.72, label = "72%" })
```
