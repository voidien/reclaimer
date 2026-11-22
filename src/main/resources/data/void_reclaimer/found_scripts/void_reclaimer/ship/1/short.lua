-- short
--
-- Saved with the log called "The Count", beside the count itself: the same clerk, the year after the fourth short harvest, when the captain stopped asking how much had come in.
--
-- The count told me what came in. The captain wanted what we were short of, and that is a different list, so I made it. It asks the
-- stores what they hold, and names every kind there are fewer of than sixty-four, the fewest first, and how far short each one is.
-- Give it a number of your own and it counts short of that. I checked the number before I used it, as a clerk checks anything he is
-- handed, and it was a good number every time. It works every time I leave the number off. I have read it until I cannot see it.
-- You can.
--
-- What it was for: for every kind of thing in the chests, barrels and other stores on the computer's network, say how many there
-- are when there are fewer than sixty-four (or fewer than the number you give), and how many short of that each one is.
--
-- You need: a computer with a chest, a barrel or any other inventory beside it, or on its wired network.
--
-- Use:   short        what there is fewer of than 64
--        short 200    what there is fewer of than 200
--
-- If it stops when you give it a number, read the line it stops at. Two things are being put side by side there that are not the
-- same kind of thing, and the machine does not say which one it was handed that way.

-- How many of a kind are enough, when nobody says.
local limit = 64
if (...) then
  if not (...):match("^%d+$") then
    printError("Use: short [number]")
    return
  end
  limit = (...)
end

local stores = { peripheral.find("inventory") }
if #stores == 0 then
  printError("short: no chest or other inventory on this network. Put this computer beside one, or on its wired network.")
  return
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

-- Every kind the stores hold together, added up over every slot of every store.
local held = {}
for _, store in ipairs(stores) do
  for _, stack in pairs(store.list()) do
    held[stack.name] = (held[stack.name] or 0) + stack.count
  end
end

print("Short of " .. limit .. ":")

local short = {}
for name, count in pairs(held) do
  if count < limit then
    short[#short + 1] = { name = name, count = count }
  end
end

-- The fewest first, and equal counts by name, so two looks read alike.
table.sort(short, function(a, b)
  if a.count ~= b.count then return a.count < b.count end
  return a.name < b.name
end)

for _, kind in ipairs(short) do
  print(("  %d %s, %d short"):format(kind.count, kind.name, limit - kind.count))
end

if #short == 0 then
  print("Nothing is short of " .. limit .. ".")
else
  print(plural(#short, "kind") .. " short of " .. limit .. ".")
end
