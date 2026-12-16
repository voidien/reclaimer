-- vr.display: CC: Tweaked's monitors as displays of the global `display` ("help vr/display-api"). The file
-- /rom/autorun/void_reclaimer_display.lua installs it once as a computer starts: display.list() then also names every monitor
-- attached to this computer, by its peripheral name, and display.get(name) gives a handle on one with the core every display shares
-- (getType, getCapabilities, getSize, getLimits, clear, setLayer, put, putAll, remove, removeLayer). The scene is kept here, in Lua, and the
-- monitor is drawn again with its own term calls (blit) after each change; nothing else of the monitor or of term is changed, so a
-- program that never calls display draws on its monitors as it always has.
--
--     local screen = display.get("right")
--     screen.setLayer("status", { public = true })
--     screen.put("status", "title", { kind = "text", x = 2, y = 1, text = "Dust 72%", colour = "lime" })
--
-- A monitor is public: anyone near sees it, so a layer must be made with public = true (a private layer never reaches a public
-- display). (Void Reclaimer's own library: it is not part of CC: Tweaked.)

local M = {}

M.TYPE = "computercraft:monitor"
M.KINDS = { "text", "rect", "line", "gauge" }
M.FRAMES = { "cells" }
M.UNITS = { "cells", "0..1" }
M.OBJECTS = 256
M.LAYERS = 64
M.LONGEST_NAME = 32
M.LONGEST_TEXT = 64
-- How far from the monitor's corner a place may be, in the layer's units, and the largest size: past it is "bad_object".
M.FARTHEST = 1024

M.UNSUPPORTED = "unsupported"
M.NO_DISPLAY = "no_display"
M.DETACHED = "detached"
M.PRIVATE = "private"
M.NO_SUCH_LAYER = "no_such_layer"
M.NO_SUCH_OBJECT = "no_such_object"
M.TOO_MANY_LAYERS = "too_many_layers"
M.FULL = "full"
M.TOO_MANY_OBJECTS = "too_many_objects"
M.BAD_OBJECT = "bad_object"
M.BAD_LAYER = "bad_layer"
M.UNNAMED = "unnamed"
M.BAD_NAME = "bad_name"

-- CC's sixteen colours, in blit's order ("0" white to "f" black), with their default palette and every name a program may give.
local BLIT = "0123456789abcdef"
local PALETTE = { 0xF0F0F0, 0xF2B233, 0xE57FD8, 0x99B2F2, 0xDEDE6C, 0x7FCC19, 0xF2B2CC, 0x4C4C4C,
  0x999999, 0x4C99B2, 0xB266E5, 0x3366CC, 0x7F664C, 0x57A64E, 0xCC4C4C, 0x111111 }
local NAMES = {
  white = 0, orange = 1, magenta = 2, light_blue = 3, lightblue = 3, yellow = 4, lime = 5, pink = 6, gray = 7, grey = 7,
  light_gray = 8, lightgray = 8, light_grey = 8, lightgrey = 8, cyan = 9, purple = 10, blue = 11, brown = 12, green = 13,
  red = 14, black = 15,
}

local function contains(list, word)
  for _, each in ipairs(list) do
    if each == word then return true end
  end
  return false
end

local function copy(list)
  local out = {}
  for i, each in ipairs(list) do out[i] = each end
  return out
end

local function argument(value, index, kind, optional)
  if type(value) ~= kind and not (optional and value == nil) then
    error(("bad argument #%d (%s expected, got %s)"):format(index, kind, type(value)), 3)
  end
end

--- Why `name` can't name a layer or object, or nil when it can: "unnamed" when blank, "bad_name" past 32 characters.
function M.badName(name)
  if not name:find("%S") then return M.UNNAMED end
  if #name > M.LONGEST_NAME then return M.BAD_NAME end
  return nil
end

--- A colour as a program gives it, or nil and why: one of CC's sixteen (colours.red), a dye or CC name ("lime", "lightBlue"),
--- 0xRRGGBB or "#RRGGBB" (drawn as the nearest of the monitor's sixteen). `fallback` when left out.
function M.colour(value, fallback)
  if value == nil then return fallback end
  if type(value) == "number" then
    if value ~= value or value < 0 or value > 0xFFFFFF or value % 1 ~= 0 then return nil end
    for i = 0, 15 do
      if value == 2 ^ i then return { index = i } end
    end
    return { rgb = value }
  end
  if type(value) ~= "string" then return nil end
  local word = value:lower():gsub("^%s+", ""):gsub("%s+$", "")
  if NAMES[word] then return { index = NAMES[word] } end
  local hex = word:match("^#(%x%x%x%x%x%x)$") or word:match("^0x(%x%x%x%x%x%x)$") or word:match("^(%x%x%x%x%x%x)$")
  if hex then return { rgb = tonumber(hex, 16) } end
  return nil
end

-- A number a place or size may be: finite, and no farther than FARTHEST.
local function place(value, fallback)
  if value == nil then return fallback end
  if type(value) ~= "number" or value ~= value or value < -M.FARTHEST or value > M.FARTHEST then return nil end
  return value
end

local function size(value, fallback)
  local got = place(value, fallback)
  if got == nil or got <= 0 then return nil end
  return got
end

local function text(value, optional)
  if value == nil and optional then return "" end
  if type(value) ~= "string" or #value < 1 or #value > M.LONGEST_TEXT then return nil end
  return value
end

--- The object `given` describes, checked and with its defaults, or nil and why ("unsupported", "bad_object"). Places are in the
--- layer's units, read when the monitor is drawn.
function M.object(given)
  local kind = given.kind
  if type(kind) ~= "string" then return nil, M.BAD_OBJECT end
  if not contains(M.KINDS, kind) then return nil, M.UNSUPPORTED end
  local o = { kind = kind }
  -- A place left out stays nil, read as the monitor's corner when drawn (1 in cells, 0 in 0..1).
  for _, key in ipairs({ "x", "y", "x2", "y2" }) do
    if given[key] ~= nil then
      o[key] = place(given[key])
      if o[key] == nil then return nil, M.BAD_OBJECT end
    end
  end
  if kind == "text" then
    o.text = text(given.text)
    o.colour = M.colour(given.colour, { index = 0 })
    o.background = M.colour(given.background, false)
    if not o.text or not o.colour or o.background == nil then return nil, M.BAD_OBJECT end
  elseif kind == "rect" then
    o.w, o.h = size(given.w, 1), size(given.h, 1)
    o.colour = M.colour(given.colour, { index = 0 })
    o.fill = given.fill
    if o.fill == nil then o.fill = true end
    if not o.w or not o.h or not o.colour or type(o.fill) ~= "boolean" then return nil, M.BAD_OBJECT end
  elseif kind == "line" then
    o.colour = M.colour(given.colour, { index = 0 })
    if not o.colour then return nil, M.BAD_OBJECT end
  else
    o.w = size(given.w, 1)
    o.value = given.value
    if o.value == nil then o.value = 0 end
    o.label = text(given.label, true)
    o.colour = M.colour(given.colour, { index = NAMES.lime })
    o.background = M.colour(given.background, { index = NAMES.gray })
    o.textColour = M.colour(given.textColour, { index = 0 })
    if not o.w or type(o.value) ~= "number" or o.value ~= o.value or not o.label or not o.colour or not o.background
        or not o.textColour then
      return nil, M.BAD_OBJECT
    end
    o.value = math.max(0, math.min(1, o.value))
  end
  return o
end

--- The options `given` gives, checked, or nil and why ("unsupported", "bad_layer"); a field left out is nil, keeping its value.
function M.options(given)
  local out = {}
  if given == nil then return out end
  if given.frame ~= nil then
    if type(given.frame) ~= "string" then return nil, M.BAD_LAYER end
    if not contains(M.FRAMES, given.frame) then return nil, M.UNSUPPORTED end
  end
  if given.units ~= nil then
    if type(given.units) ~= "string" then return nil, M.BAD_LAYER end
    if not contains(M.UNITS, given.units) then return nil, M.UNSUPPORTED end
    out.units = given.units
  end
  for _, key in ipairs({ "x", "y" }) do
    if given[key] ~= nil then
      out[key] = place(given[key])
      if out[key] == nil then return nil, M.BAD_LAYER end
    end
  end
  for _, key in ipairs({ "shown", "public" }) do
    if given[key] ~= nil and type(given[key]) ~= "boolean" then return nil, M.BAD_LAYER end
    out[key] = given[key]
  end
  return out
end

-- The blit character of a colour on a monitor of the palette `palette` (sixteen 0xRRGGBB): its own, or the nearest.
local function blitOf(colour, palette)
  if colour.index then return BLIT:sub(colour.index + 1, colour.index + 1) end
  local r, g, b = math.floor(colour.rgb / 65536), math.floor(colour.rgb / 256) % 256, colour.rgb % 256
  local best, bestDistance = 0, math.huge
  for i = 0, 15 do
    local p = palette[i + 1]
    local dr, dg, db = math.floor(p / 65536) - r, math.floor(p / 256) % 256 - g, p % 256 - b
    local distance = dr * dr + dg * dg + db * db
    if distance < bestDistance then best, bestDistance = i, distance end
  end
  return BLIT:sub(best + 1, best + 1)
end

-- The monitor's palette now, or CC's default where it gives none.
local function paletteOf(monitor)
  local palette = {}
  for i = 0, 15 do
    local r, g, b
    if monitor.getPaletteColour then r, g, b = monitor.getPaletteColour(2 ^ i) end
    if type(r) == "number" and type(g) == "number" and type(b) == "number" then
      palette[i + 1] = math.floor(r * 255 + 0.5) * 65536 + math.floor(g * 255 + 0.5) * 256 + math.floor(b * 255 + 0.5)
    else
      palette[i + 1] = PALETTE[i + 1]
    end
  end
  return palette
end

--- The cells of a scene drawn on a monitor `width` by `height`: three lists of `height` strings (text, text colour, background,
--- as blit takes them). Layers in the order made, objects in the order put (one put in place of another keeps its place);
--- a hidden layer is left out. The ground is black. `palette` is sixteen 0xRRGGBB (CC's default when nil). The fourth value is how
--- many cells the draw visited, on the monitor or off it: what a draw costs, whatever its objects' sizes. When `at` ({ x, y }) is
--- given, at.layer and at.id are set to the last object drawn on that cell: the topmost one there, as the monitor shows it.
function M.draw(scene, width, height, palette, at)
  palette = palette or PALETTE
  local chars, fgs, bgs = {}, {}, {}
  for y = 1, height do
    chars[y], fgs[y], bgs[y] = {}, {}, {}
    for x = 1, width do chars[y][x], fgs[y][x], bgs[y][x] = " ", "0", "f" end
  end
  local walked = 0
  local layerName, id
  local function set(x, y, char, fg, bg)
    walked = walked + 1
    if at and x == at.x and y == at.y then at.layer, at.id = layerName, id end
    if x >= 1 and x <= width and y >= 1 and y <= height then
      if char then chars[y][x] = char end
      if fg then fgs[y][x] = fg end
      if bg then bgs[y][x] = bg end
    end
  end
  for _, eachLayer in ipairs(scene.order) do
    layerName = eachLayer
    local layer = scene.layers[layerName]
    if layer.shown then
      local fraction = layer.units == "0..1"
      -- A place in the layer's units to a cell: cells count from 1 at the top left.
      local corner = fraction and 0 or 1
      -- 0..1 runs across the whole monitor, its 1 on the last cell.
      local function cell(at, offset, cells)
        if at == nil then at = corner end
        local v = offset + at
        if not fraction then return math.floor(v) end
        if v == 1 then return cells end
        return math.floor(v * cells) + 1
      end
      local function col(x) return cell(x, layer.x, width) end
      local function row(y) return cell(y, layer.y, height) end
      local function across(w) if fraction then return math.max(1, math.floor(w * width + 0.5)) end return math.max(1, math.floor(w + 0.5)) end
      local function down(h) if fraction then return math.max(1, math.floor(h * height + 0.5)) end return math.max(1, math.floor(h + 0.5)) end
      for _, eachId in ipairs(layer.order) do
        id = eachId
        local o = layer.objects[id]
        local x, y = col(o.x), row(o.y)
        if o.kind == "text" then
          local fg = blitOf(o.colour, palette)
          local bg = o.background and blitOf(o.background, palette)
          for i = 1, #o.text do set(x + i - 1, y, o.text:sub(i, i), fg, bg) end
        elseif o.kind == "rect" then
          local bg = blitOf(o.colour, palette)
          local w, h = across(o.w), down(o.h)
          for cy = math.max(y, 1), math.min(y + h - 1, height) do
            for cx = math.max(x, 1), math.min(x + w - 1, width) do
              if o.fill or cy == y or cy == y + h - 1 or cx == x or cx == x + w - 1 then set(cx, cy, " ", nil, bg) end
            end
          end
        elseif o.kind == "line" then
          local bg = blitOf(o.colour, palette)
          local x2, y2 = col(o.x2), row(o.y2)
          local steps = math.max(math.abs(x2 - x), math.abs(y2 - y))
          -- Only the steps that can fall on the monitor are walked: a line from far off it costs no more than one across it.
          local first, last = 0, steps
          if steps > 0 then
            local function clip(from, to, low, high)
              if from == to then
                if from < low or from > high then first, last = 1, 0 end
                return
              end
              local a, b = (low - 1 - from) / (to - from) * steps, (high + 1 - from) / (to - from) * steps
              if a > b then a, b = b, a end
              first, last = math.max(first, math.floor(a)), math.min(last, math.ceil(b))
            end
            clip(x, x2, 1, width)
            clip(y, y2, 1, height)
          end
          for i = first, last do
            local t = steps == 0 and 0 or i / steps
            set(math.floor(x + (x2 - x) * t + 0.5), math.floor(y + (y2 - y) * t + 0.5), " ", nil, bg)
          end
        else
          local w = across(o.w)
          local full = math.floor(o.value * w + 0.5)
          local fill, empty, fg = blitOf(o.colour, palette), blitOf(o.background, palette), blitOf(o.textColour, palette)
          -- Only the cells on the monitor are walked: a gauge 1,024 monitors long costs no more than one across it.
          for i = math.max(1, 2 - x), math.min(w, width - x + 1) do
            local char = i <= #o.label and o.label:sub(i, i) or " "
            set(x + i - 1, y, char, fg, i <= full and fill or empty)
          end
        end
      end
    end
  end
  local text, fg, bg = {}, {}, {}
  for y = 1, height do
    text[y], fg[y], bg[y] = table.concat(chars[y]), table.concat(fgs[y]), table.concat(bgs[y])
  end
  return text, fg, bg, walked
end

--- The layer and id of the object on the cell x, y of a monitor `width` by `height` showing `scene`, or nil when none is: the
--- topmost, as M.draw stacks them (a hidden layer is left out; a rect without fill is only its edge).
function M.hit(scene, width, height, x, y)
  local at = { x = x, y = y }
  M.draw(scene, width, height, nil, at)
  return at.layer, at.id
end

--- A handle on the monitor `name` through `peripherals` (CC's peripheral API): the display core, with a scene kept here. The second
--- value is hit(x, y): the layer and id of the object on that cell of the monitor now, or nil (the handle does not carry it).
function M.monitor(name, peripherals)
  local scene = { layers = {}, order = {}, objects = 0 }
  local handle = {}

  local function attached()
    if not peripherals.isPresent(name) then return nil end
    local isMonitor
    if peripherals.hasType then isMonitor = peripherals.hasType(name, "monitor") else isMonitor = peripherals.getType(name) == "monitor" end
    if not isMonitor then return nil end
    return peripherals.wrap(name)
  end

  -- The rows as last drawn on the monitor (its size, then text, text colours and backgrounds), or nil: all are drawn next time.
  local drawn

  local function forget()
    scene.layers, scene.order, scene.objects = {}, {}, 0
    drawn = nil
  end

  -- Draws the scene on the monitor: the rows that differ from the last drawn, every row when its size changed or nothing is
  -- drawn yet; its cursor and colours are put back after. A change that alters no cell blits nothing, so CC sends nothing. False
  -- when the monitor went away or re-formed partway (its calls error): its scene is forgotten.
  local function redraw(monitor)
    local ok, width, height = pcall(monitor.getSize)
    if not ok or type(width) ~= "number" or type(height) ~= "number" then forget() return false end
    local palette
    ok, palette = pcall(paletteOf, monitor)
    if not ok then forget() return false end
    local text, fg, bg = M.draw(scene, width, height, palette)
    if not drawn or drawn.width ~= width or drawn.height ~= height then
      drawn = { width = width, height = height, text = {}, fg = {}, bg = {} }
    end
    local rows = {}
    for y = 1, height do
      if drawn.text[y] ~= text[y] or drawn.fg[y] ~= fg[y] or drawn.bg[y] ~= bg[y] then rows[#rows + 1] = y end
    end
    if #rows == 0 then return true end
    ok = pcall(function()
      local cx, cy = monitor.getCursorPos()
      local textColour, backgroundColour = monitor.getTextColour(), monitor.getBackgroundColour()
      for _, y in ipairs(rows) do
        monitor.setCursorPos(1, y)
        monitor.blit(text[y], fg[y], bg[y])
        drawn.text[y], drawn.fg[y], drawn.bg[y] = text[y], fg[y], bg[y]
      end
      monitor.setCursorPos(cx, cy)
      monitor.setTextColour(textColour)
      monitor.setBackgroundColour(backgroundColour)
    end)
    if not ok then forget(); return false end
    return true
  end

  -- The monitor, or nil when it is gone; its scene goes with it.
  local function reach()
    local monitor = attached()
    if not monitor then forget() end
    return monitor
  end

  function handle.getType() return M.TYPE end

  function handle.getCapabilities()
    return { dimensions = 2, kinds = copy(M.KINDS), frames = copy(M.FRAMES), units = copy(M.UNITS), events = { "display_click" }, public = true }
  end

  function handle.getSize()
    local monitor = attached()
    if not monitor then return nil end
    local ok, width, height = pcall(monitor.getSize)
    if not ok or type(width) ~= "number" then return nil end
    return { width = width, height = height }
  end

  function handle.getLimits() return { objects = M.OBJECTS, layers = M.LAYERS } end

  function handle.clear()
    local monitor = reach()
    if not monitor then return false, M.DETACHED end
    forget()
    if not redraw(monitor) then return false, M.DETACHED end
    return true
  end

  function handle.setLayer(layerName, options)
    argument(layerName, 1, "string")
    argument(options, 2, "table", true)
    local given, why = M.options(options)
    if not given then return false, why end
    local monitor = reach()
    if not monitor then return false, M.DETACHED end
    why = M.badName(layerName)
    if why then return false, why end
    local layer = scene.layers[layerName]
    if given.public == false or (not layer and given.public ~= true) then return false, M.PRIVATE end
    if not layer then
      if #scene.order >= M.LAYERS then return false, M.TOO_MANY_LAYERS end
      layer = { units = "cells", x = 0, y = 0, shown = true, objects = {}, order = {} }
      scene.layers[layerName] = layer
      scene.order[#scene.order + 1] = layerName
    end
    for _, key in ipairs({ "units", "x", "y", "shown" }) do
      if given[key] ~= nil then layer[key] = given[key] end
    end
    if not redraw(monitor) then return false, M.DETACHED end
    return true
  end

  function handle.put(layerName, id, object)
    argument(layerName, 1, "string")
    argument(id, 2, "string")
    argument(object, 3, "table")
    local o, why = M.object(object)
    if not o then return false, why end
    local monitor = reach()
    if not monitor then return false, M.DETACHED end
    local layer = scene.layers[layerName]
    if not layer then return false, M.NO_SUCH_LAYER end
    why = M.badName(id)
    if why then return false, why end
    if not layer.objects[id] then
      if scene.objects >= M.OBJECTS then return false, M.FULL end
      layer.order[#layer.order + 1] = id
      scene.objects = scene.objects + 1
    end
    layer.objects[id] = o
    if not redraw(monitor) then return false, M.DETACHED end
    return true
  end

  --- Puts every object of `objects` (id to object table) in the layer as one change, checked whole as the core's `putAll` is:
  -- an unsupported kind anywhere first, then each object in id order; one refused, nothing changes: false, why and its id.
  function handle.putAll(layerName, objects)
    argument(layerName, 1, "string")
    argument(objects, 2, "table")
    local ids = {}
    for id, value in pairs(objects) do
      if type(id) ~= "string" then error("bad argument #2 (the ids must be strings, got " .. type(id) .. ")", 2) end
      if type(value) ~= "table" then error("bad argument #2 (each object must be a table, got " .. type(value) .. ")", 2) end
      ids[#ids + 1] = id
    end
    if #ids == 0 then return true end
    if #ids > M.OBJECTS then return false, M.TOO_MANY_OBJECTS end
    table.sort(ids)
    for _, id in ipairs(ids) do
      local kind = objects[id].kind
      if type(kind) == "string" and not contains(M.KINDS, kind) then return false, M.UNSUPPORTED, id end
    end
    local made = {}
    for _, id in ipairs(ids) do
      local o, why = M.object(objects[id])
      if not o then return false, why, id end
      made[id] = o
    end
    local monitor = reach()
    if not monitor then return false, M.DETACHED end
    local layer = scene.layers[layerName]
    if not layer then return false, M.NO_SUCH_LAYER end
    local count = scene.objects
    for _, id in ipairs(ids) do
      local why = M.badName(id)
      if why then return false, why, id end
      if not layer.objects[id] then
        count = count + 1
        if count > M.OBJECTS then return false, M.FULL, id end
      end
    end
    for _, id in ipairs(ids) do
      if not layer.objects[id] then
        layer.order[#layer.order + 1] = id
        scene.objects = scene.objects + 1
      end
      layer.objects[id] = made[id]
    end
    if not redraw(monitor) then return false, M.DETACHED end
    return true
  end

  function handle.remove(layerName, id)
    argument(layerName, 1, "string")
    argument(id, 2, "string")
    local monitor = reach()
    if not monitor then return false, M.DETACHED end
    local layer = scene.layers[layerName]
    if not layer then return false, M.NO_SUCH_LAYER end
    if not layer.objects[id] then return false, M.NO_SUCH_OBJECT end
    layer.objects[id] = nil
    for i, each in ipairs(layer.order) do
      if each == id then table.remove(layer.order, i) break end
    end
    scene.objects = scene.objects - 1
    if not redraw(monitor) then return false, M.DETACHED end
    return true
  end

  function handle.removeLayer(layerName)
    argument(layerName, 1, "string")
    local monitor = reach()
    if not monitor then return false, M.DETACHED end
    local layer = scene.layers[layerName]
    if not layer then return false, M.NO_SUCH_LAYER end
    scene.objects = scene.objects - #layer.order
    scene.layers[layerName] = nil
    for i, each in ipairs(scene.order) do
      if each == layerName then table.remove(scene.order, i) break end
    end
    if not redraw(monitor) then return false, M.DETACHED end
    return true
  end

  local function hit(x, y)
    if type(x) ~= "number" or type(y) ~= "number" then return nil end
    local monitor = attached()
    if not monitor then return nil end
    local ok, width, height = pcall(monitor.getSize)
    if not ok or type(width) ~= "number" or type(height) ~= "number" then return nil end
    return M.hit(scene, width, height, x, y)
  end

  return handle, hit
end

--- The names of the monitors attached now, in `peripherals.getNames()`'s order.
function M.monitors(peripherals)
  local names = {}
  for _, name in ipairs(peripherals.getNames()) do
    local isMonitor
    if peripherals.hasType then isMonitor = peripherals.hasType(name, "monitor") else isMonitor = peripherals.getType(name) == "monitor" end
    if isMonitor then names[#names + 1] = name end
  end
  return names
end

--- Adds the monitors to `api` (the global display table): list() names them after the displays it gave, and get(name) gives a
--- monitor's handle (the same one each time, so its scene lasts until the computer stops) where the core reaches no display by the
--- name; otherwise what the core gave, its third value (why) too. Installing twice changes nothing a program sees: the second asks the first, and names are listed once.
--- With `system` (CC's os), a touch on a monitor's object also becomes a display_click (M.clicks).
function M.install(api, peripherals, system)
  local coreList, coreGet = api.list, api.get
  local handles, hits = {}, {}
  if type(system) == "table" then M.clicks(system, hits) end
  api.list = function()
    local names, seen = {}, {}
    for _, name in ipairs(coreList()) do
      if not seen[name] then names[#names + 1], seen[name] = name, true end
    end
    for _, name in ipairs(M.monitors(peripherals)) do
      if not seen[name] then names[#names + 1], seen[name] = name, true end
    end
    return names
  end
  api.get = function(name)
    -- Everything the core gave is passed on: its handle, or nil, "no_display" and why it is out of reach ("no_link", ...).
    local got = table.pack(coreGet(name))
    if got[1] then return got[1] end
    if contains(M.monitors(peripherals), name) then
      if not handles[name] then handles[name], hits[name] = M.monitor(name, peripherals) end
      return handles[name]
    end
    if got[2] == nil then return nil, M.NO_DISPLAY end
    return table.unpack(got, 1, got.n)
  end
end

--- Wraps system.pullEventRaw (CC's os) so that a monitor_touch on an object a monitor of `hits` (name to hit(x, y)) shows also queues
--- display_click, name, layer, id, player (nil: a monitor cannot know who touched it), x, y, after it. The touch itself is handed on
--- unchanged. Every coroutine that pulls sees the same touch (the shell and rednet both pull), so one touch is turned into a click
--- once: a touch the same as the last, in the same tick (os.clock), is the same touch. A touch on no object queues nothing.
function M.clicks(system, hits)
  local pull, queue = system.pullEventRaw, system.queueEvent
  if type(pull) ~= "function" or type(queue) ~= "function" then return end
  local last
  system.pullEventRaw = function(...)
    local event = table.pack(pull(...))
    if event[1] == "monitor_touch" and hits[event[2]] then
      local name, x, y = event[2], event[3], event[4]
      local tick = system.clock and system.clock()
      if not (last and last.name == name and last.x == x and last.y == y and last.tick == tick) then
        last = { name = name, x = x, y = y, tick = tick }
        local ok, layer, id = pcall(hits[name], x, y)
        if ok and layer ~= nil then queue("display_click", name, layer, id, nil, x, y) end
      end
    end
    return table.unpack(event, 1, event.n)
  end
end

return M
