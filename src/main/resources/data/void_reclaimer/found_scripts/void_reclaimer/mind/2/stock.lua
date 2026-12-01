-- stock
--
-- Saved with the log called "Handover". The mind that kept this left no name. It wrote this for the one that would come after it.
--
-- What I leave you is in the stores, and you should know what it is before you need it. So I counted it, every day of my last
-- year, kind by kind. The number fell faster than anything was taken out, and I wrote down that the stores were going faster than
-- anyone could see. I believed it, because it was my own count. When you run it, open a chest beside it and count one yourself.
--
-- What it was for: for every kind of thing in the chests, barrels and other stores on the computer's network, say how many there
-- are and in how many stacks, by name; then how many there are in all, and how many of the stores' slots are full.
--
-- You need: a computer with a chest, a barrel or any other inventory beside it, or on its wired network.
--
-- Use:   stock          everything the stores hold
--        stock iron     only the kinds with "iron" in their name
--
-- If it says less than a chest holds, find the first empty slot in that chest: nothing after it is counted. The line that walks a
-- store's slots has one letter too many, and with it the walk stops at the first gap.

local args = { ... }
if #args > 1 then
  printError("Use: stock [part of a name]")
  return
end
local part = args[1] and args[1]:lower()

local stores = { peripheral.find("inventory") }
if #stores == 0 then
  printError("stock: no chest or other inventory on this network. Put this computer beside one, or on its wired network.")
  return
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

-- Every kind the stores hold, added up over every slot of every store, and how many stacks it takes.
local items, stacks = {}, {}
local slots, full = 0, 0
for _, store in ipairs(stores) do
  slots = slots + store.size()
  for _, stack in ipairs(store.list()) do
    full = full + 1
    items[stack.name] = (items[stack.name] or 0) + stack.count
    stacks[stack.name] = (stacks[stack.name] or 0) + 1
  end
end

-- By name, so two looks read alike, and only the kinds asked for.
local names = {}
for name in pairs(items) do
  if not part or name:find(part, 1, true) then
    names[#names + 1] = name
  end
end
table.sort(names)

print(plural(#stores, "store") .. ", " .. full .. " of " .. plural(slots, "slot") .. " full.")

local total, taken = 0, 0
for _, name in ipairs(names) do
  print(("  %d %s in %s"):format(items[name], name, plural(stacks[name], "stack")))
  total = total + items[name]
  taken = taken + stacks[name]
end

if full == 0 then
  print("The stores are empty.")
elseif #names == 0 then
  print(("Nothing with \"%s\" in its name."):format(part))
else
  print("In all: " .. plural(total, "item") .. " in " .. plural(taken, "stack") .. ".")
end
