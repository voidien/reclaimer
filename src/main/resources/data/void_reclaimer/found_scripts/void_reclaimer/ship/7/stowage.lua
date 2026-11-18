-- stowage
--
-- Saved with the log called "Manifest", beside manifest, dispatch and rota: the ferry's quartermaster, who kept the holds while the purser kept the people.
--
-- Every hold on the ship had a number on the door, and every number was wrong by the end, because everyone counted from the
-- slot they could see. I wrote this to count them properly, and it counts, and it is one short. I know it is one short: the
-- hold I know best has a sack of seed in its last corner, and the sack is never on the list. I have read this file twice
-- through and I cannot see where the sack goes. You can.
--
-- What it was for: say what is in each chest, barrel or other store on the computer's network. For each one, how many slots
-- are in use of how many it has, how many things in all, and how many of each kind, the most first. When there is more than
-- one store it says the total after them.
--
-- You need: a computer with a chest, a barrel or any other inventory beside it, or on its wired network.
--
-- Use:   stowage
--
-- If a count comes out one short, look at where each count starts and where it ends. A hold of twenty-seven slots has
-- twenty-seven.

local stores = { peripheral.find("inventory") }
if #stores == 0 then
  printError("stowage: no chest or other inventory on this network. Put this computer beside one, or on its wired network.")
  return
end

table.sort(stores, function(a, b) return peripheral.getName(a) < peripheral.getName(b) end)

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local all = { used = 0, size = 0, items = 0 }

for _, store in ipairs(stores) do
  local size = store.size()
  local held = store.list()
  local used, items, kinds = 0, 0, {}
  -- Every slot of the store, from the first to the last.
  for slot = 1, size - 1 do
    local stack = held[slot]
    if stack then
      used = used + 1
      items = items + stack.count
      kinds[stack.name] = (kinds[stack.name] or 0) + stack.count
    end
  end

  print(("%s: %d of %s in use, %s."):format(peripheral.getName(store), used, plural(size, "slot"), plural(items, "item")))
  local names = {}
  for name in pairs(kinds) do names[#names + 1] = name end
  table.sort(names, function(a, b)
    if kinds[a] ~= kinds[b] then return kinds[a] > kinds[b] end
    return a < b
  end)
  for _, name in ipairs(names) do
    print(("  %d %s"):format(kinds[name], name))
  end

  all.used = all.used + used
  all.size = all.size + size
  all.items = all.items + items
end

if #stores > 1 then
  print(("All %s: %d of %s in use, %s."):format(plural(#stores, "store"), all.used, plural(all.size, "slot"), plural(all.items, "item")))
end
