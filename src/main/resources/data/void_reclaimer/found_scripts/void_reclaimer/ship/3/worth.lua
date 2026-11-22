-- worth
--
-- Saved with the log called "The Forest Trade", beside ledger: the factor who kept the books for the sale wrote it too, the year after.
--
-- Nobody asked what the woods were worth, so a year too late I asked, and made a list. It is short, and it is mine: an emerald
-- for a log, two for an ingot of iron, five for gold, twelve for a diamond. Change it to the prices you find. This adds up what
-- your stores hold at those prices and says what the stock is worth in emeralds, kind by kind, the dearest line first. What is
-- not on the list is said, and is left out of the sum. I have checked every line of it by hand, every season, and each line comes
-- out right, and the last one never does. I have read it until I cannot see it. You can.
--
-- What it was for: for every kind of thing in the chests, barrels and other stores on the computer's network, say how many there
-- are, what one is worth, and what they come to, then what all of it comes to.
--
-- You need: a computer with a chest, a barrel or any other inventory beside it, or on its wired network.
--
-- Use:   worth
--
-- If it stops after the list, read the line it stops at for a name that nothing in the program ever made. It asks for one word
-- and the program has another, and the two are not spelled alike.

-- What one of each is worth, in emeralds. A kind that is not here is not for sale.
local PRICE = {
  ["minecraft:oak_log"] = 1,
  ["minecraft:iron_ingot"] = 2,
  ["minecraft:gold_ingot"] = 5,
  ["minecraft:diamond"] = 12,
  ["minecraft:emerald"] = 1,
}

local stores = { peripheral.find("inventory") }
if #stores == 0 then
  printError("worth: no chest or other inventory on this network. Put this computer beside one, or on its wired network.")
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

local priced, unpriced, total = {}, {}, 0
for name, count in pairs(held) do
  local each = PRICE[name]
  if each then
    priced[#priced + 1] = { name = name, count = count, each = each, value = count * each }
    total = total + count * each
  else
    unpriced[#unpriced + 1] = { name = name, count = count }
  end
end

-- The line worth the most first, and equal lines by name, so two looks read alike.
table.sort(priced, function(a, b)
  if a.value ~= b.value then return a.value > b.value end
  return a.name < b.name
end)
table.sort(unpriced, function(a, b) return a.name < b.name end)

for _, kind in ipairs(priced) do
  print(("  %d %s at %d each: %s"):format(kind.count, kind.name, kind.each, plural(kind.value, "emerald")))
end
for _, kind in ipairs(unpriced) do
  print(("  %d %s: not on the list"):format(kind.count, kind.name))
end

print("Worth: " .. pluarl(total, "emerald") .. ".")
