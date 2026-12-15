# The `hud` API

Every computer, turtle and pocket computer has a global `hud` (no block beside it): a program draws on the HUD of the player its computer counts as (see "Who placed a computer": its placer, a turtle's hand placer, a pocket computer's holder), and only while that player is on the server and their core carries a HUD Link. A change gives `true`, or `false` and why; a read gives its value, or `nil` and why. With no such player the why is `"no_player"`, `"player_offline"` or `"no_link"`.

Each computer gets its own panel on the right of the HUD, titled with its label (or "Computer #12"), its lines over its gauges, in index order with gaps closed; the panels of several computers stack. All of one player's computers share 16 lines and 8 gauges (config `cc.hudLines`, `cc.hudGauges`): a new one past that gives `false, "too_many_lines"` or `"too_many_gauges"`, a line already there can always change. A computer may make 10 changes a second (`cc.hudRate`), counted over the server's last 20 ticks; past it a change gives `false, "too_fast"` and nothing is drawn (`clear()` and the reads are never counted). A panel is never saved: it goes when its computer stops, reboots, unloads or breaks, when the computer stops counting as that player's, when the Link comes out and when the player leaves. Text is plain (formatting codes are taken out): lines at most 48 characters, labels 24, the title 32; the HUD cuts a longer one with "...". Colours as on the Holo Projector: `0xRRGGBB`, `"#RRGGBB"` or a dye name such as `"cyan"`.

A program's waypoints are the player's own saved waypoints, made by the computer (source `void_reclaimer:computer/<id>`): shown on the HUD, never a place a jump drive jumps to, counting toward the player's 32 (`jump.mostMarks`), and at most 16 over all the player's computers (`cc.hudWaypoints`). A program reads every waypoint of its player but changes and removes only its own computer's.

- `isLinked()`: `true` while this computer can draw, or `false` and why
- `setLine(n, text[, colour])`: sets line `n` (1 to 16) of this computer's panel; `nil` text takes it away. `true`, or `false` and `"no_such_line"`, `"too_many_lines"`, `"too_fast"`
- `setLines({ ... }[, colour])`: every line of this computer's panel at once, numbered from 1, one change; `{}` takes them away. Refused whole past the lines left
- `setGauge(n, label, value[, colour])`: sets gauge `n` (1 to 8): a bar with its label and its value from 0 to 1 (held to that range); `nil` label takes it away. `"no_such_gauge"`, `"too_many_gauges"`
- `clear()`: takes this computer's whole panel away
- `addWaypoint(name, x, y, z[, colour])`: a waypoint in this computer's dimension, shown on the HUD, or this computer's own of that name moved (keeping its show switch). `false` and `"name_taken"` (the player's or another computer's), `"unnamed"`, `"bad_position"` (past 30,000,000 or not a number), `"too_many_waypoints"`, `"full"`
- `removeWaypoint(name)`: removes one this computer made; `"not_yours"`, `"no_such_waypoint"`
- `showWaypoint(name, shown)`: shows or hides one this computer made on the HUD; `"not_yours"`, `"no_such_waypoint"`
- `getWaypoints()`: every waypoint of the player: a list of `{ name, x, y, z, dimension, colour, shown, source, mine }`, `mine` for this computer's; or `nil` and why
- `getLimits()`: `{ lines, gauges, rate, waypoints, mostWaypoints }`, and while this computer can draw `linesUsed`, `gaugesUsed` and `waypointsUsed` over all its player's computers

```lua
-- A fuel panel and a waypoint at the depot
hud.setLines({ "Reactor online", "Cargo 3/8" })
hud.setGauge(1, "Fuel", 0.82, "lime")
hud.addWaypoint("Depot", 120, 64, -340, "orange")
local ok, why = hud.setLine(3, "Docked")
if not ok then print("HUD: " .. why) end
```
