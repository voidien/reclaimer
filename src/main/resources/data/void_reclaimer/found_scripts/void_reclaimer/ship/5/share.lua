-- share
--
-- Saved with the log called "The Lots". The same clerk's hand as the board in the square, from the winter before the drawing.
--
-- Before there were lots there were shares. Whatever came in was split as evenly as it would go, and what would not go evenly
-- was written down, because what is left over is what people quarrel about. This splits what the stores hold the same way: give
-- it a number of ways, and it says for every kind how many each share gets and how many are over, and at the end how many are
-- over in all. All that winter it never once found anything over, and I was glad of it, and I said so in the square. I had not
-- read the lines above the last one.
--
-- What it was for: for every kind of thing in the chests, barrels and other stores on the computer's network, say how many each
-- share would get if it were split that many ways, as evenly as it goes, and how many would be left over; then the whole of what
-- is left over.
--
-- You need: a computer with a chest, a barrel or any other inventory beside it, or on its wired network.
--
-- Use:   share 4      split everything four ways
--
-- If the last line says nothing is left over while a line above it says some are, read the line that adds to the total. One word
-- on it makes a second total with the same name, and the last line reads the first one, which nothing ever added to.

local typed = ...
if not typed or not typed:match("^%d+$") or tonumber(typed) < 1 then
  printError("Use: share <ways>")
  return
end
local ways = tonumber(typed)

local stores = { peripheral.find("inventory") }
if #stores == 0 then
  printError("share: no chest or other inventory on this network. Put this computer beside one, or on its wired network.")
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

-- By name, so two looks read alike.
local names = {}
for name in pairs(held) do
  names[#names + 1] = name
end
table.sort(names)

print("Split " .. plural(ways, "way") .. ":")

-- What will not split evenly, added up over every kind.
local over = 0
for _, name in ipairs(names) do
  local each = math.floor(held[name] / ways)
  local left = held[name] % ways
  print(("  %s: %d each, %d over"):format(name, each, left))
  local over = over + left
end

if #names == 0 then
  print("The stores are empty.")
elseif over == 0 then
  print("Nothing left over.")
else
  print(plural(over, "item") .. " left over.")
end
