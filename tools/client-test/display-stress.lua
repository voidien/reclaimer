-- The display API's worst cases (tools/client-test/display-stress.sh, perf-ab --stress): `stress tris|shapes|moving|clear` on a CC
-- computer with a HUD Link Mk II fitted. tris: triangles at the limit (42 spheres and 10 boxes, 8184 triangles); shapes: objects at the
-- limit (200 texts and 56 boxes); mesh: one mesh of 8192 triangles, the limit as one shape (a wavy 64 x 64 sheet, ar-mesh); moving: the tris layer put again every 0.05 s, the full rate, until the program is stopped; clear: none.
-- Each prints "putAll true" once its layer is in, which the driver checks.
local mode = ... or "tris"
local w = display.get("world")
w.clear()
if mode == "clear" then print("cleared") return end
print("layer", w.setLayer("a"))
local t = {}
if mode == "shapes" then
  for i = 1, 200 do
    t["x" .. i] = { kind = "text", x = (i % 20) * 0.6 - 6, y = 96 + math.floor(i / 20) * 0.5, z = 10, text = "LINE " .. i, size = 0.25, colour = 0x00ffff }
  end
  for i = 1, 56 do
    t["c" .. i] = { kind = "box", x = (i % 14) * 0.7 - 5, y = 103 + math.floor(i / 14) * 0.7, z = 10, w = 0.4, h = 0.4, d = 0.4, colour = 0x66ff66 }
  end
elseif mode == "mesh" then
  local tri, n = {}, 64
  local function corner(i, j)
    local x, y = i / n * 10 - 5, j / n * 8 + 96
    return x, y, 10 + 0.6 * math.sin(i / 5) * math.cos(j / 7)
  end
  local function put(i, j)
    local x, y, z = corner(i, j)
    tri[#tri + 1] = x; tri[#tri + 1] = y; tri[#tri + 1] = z
  end
  for i = 0, n - 1 do
    for j = 0, n - 1 do
      put(i, j); put(i + 1, j); put(i + 1, j + 1)
      put(i, j); put(i + 1, j + 1); put(i, j + 1)
    end
  end
  t.m = { kind = "mesh", triangles = tri, colour = 0x33ccff, alpha = 0.7 }
else
  for i = 1, 42 do
    t["s" .. i] = { kind = "sphere", x = (i % 7) * 1.6 - 5, y = 98 + math.floor(i / 7) * 1.3, z = 10, r = 0.55, colour = 0x33ccff, alpha = 0.7 }
  end
  for i = 1, 10 do
    t["b" .. i] = { kind = "box", x = i - 5, y = 96, z = 9, w = 0.5, h = 0.5, d = 0.5, colour = 0xff8800 }
  end
end
print("putAll", w.putAll("a", t))
if mode ~= "moving" then return end
local n, refused = 0, 0
while true do
  n = n + 1
  for _, v in pairs(t) do v.z = 10 + math.sin(n / 10) end
  if not w.putAll("a", t) then refused = refused + 1 end
  if n % 100 == 0 then print("changes", n, "refused", refused) end
  sleep(0.05)
end
