-- ledger
--
-- Saved with the log called "The Forest Trade". The factor who kept the books for the sale wrote it.
--
-- They gave us a full stack of emeralds for the eastern woods, and it was the best price anyone had seen, so nobody
-- asked what the woods were worth. I wrote down what went out and what came in, every time, in the same book. This is
-- that book, for your stores: it looks at every chest and other inventory on the computer's network, and when what
-- they hold together has changed, it says what went out and what came in. Stock moved from one store to another
-- changes nothing, and is not a trade. It sells nothing, and it buys nothing. A factor only keeps the book, and the
-- book is worth having when the price turns out to have been a good one.
--
-- You need: a computer with a chest, a Station Core's storage or any other inventory beside it, or on its wired
-- network (a wired modem on the computer and on each store).
--
-- Use:   ledger          look every 10 seconds
--        ledger 60       look every minute
--
-- Each change goes on the screen and on /ledger.log, a line a change, with the day. A store that joins the network or
-- leaves it is said, and the look after it starts the count again, for a store that went dark is not a sale.
--
-- Anything with an inventory is a store, a machine's output slots too, so what a machine makes is an In. A stack that
-- moves between two stores while one look is reading them may be counted twice or missed, and the book shows a false
-- In or Out for it; the next look puts it right, with the opposite line.

local every = math.floor(tonumber((...)) or 10)
if every < 1 then every = 1 end

local BOOK = "/ledger.log"

local function plural(n, word)
  return ("%d %s%s"):format(n, word, n == 1 and "" or "s")
end

-- What the stores hold together: each item's id to how many, the items in all, and the names of the stores that
-- answered. A store that does not answer is left out of the look, and so is not counted as empty.
local function look()
  local totals, names, items = {}, {}, 0
  for _, store in ipairs({ peripheral.find("inventory") }) do
    local ok, held = pcall(store.list)
    -- a store that went away is left out, but Ctrl+T reaches a call as an error too, and it still ends the program
    if not ok and tostring(held):find("Terminated", 1, true) then error("Terminated", 0) end
    if ok and type(held) == "table" then
      names[#names + 1] = peripheral.getName(store)
      for _, stack in pairs(held) do
        totals[stack.name] = (totals[stack.name] or 0) + stack.count
        items = items + stack.count
      end
    end
  end
  table.sort(names)
  return totals, names, items
end

local function kinds(totals)
  local count = 0
  for _ in pairs(totals) do count = count + 1 end
  return count
end

-- "emerald 64, oak_log 12": the ids without their mod, in the order they read, so two lines read alike.
local function describe(items)
  local parts = {}
  for id, count in pairs(items) do
    parts[#parts + 1] = { short = (id:gsub("^[^:]*:", "")), id = id, count = count }
  end
  table.sort(parts, function(a, b)
    if a.short ~= b.short then return a.short < b.short end
    return a.id < b.id
  end)
  local words = {}
  for _, part in ipairs(parts) do
    words[#words + 1] = part.short .. " " .. part.count
  end
  return table.concat(words, ", ")
end

local function write(line)
  local file = fs.open(BOOK, "a")
  if file then
    file.writeLine(("Day %d. %s"):format(os.day(), line))
    file.close()
  end
end

local function say(line)
  print(line)
  write(line)
end

local totals, names, items = look()
if #names == 0 then
  printError("ledger: no chest or other inventory on this network")
  return
end

print(("The Ledger: %s, %s of %s. Looking every %s. Hold Ctrl+T to stop."):format(
  plural(#names, "store"), plural(items, "item"), plural(kinds(totals), "kind"), plural(every, "second")))

while true do
  sleep(every)
  local nowTotals, nowNames, nowItems = look()
  if table.concat(nowNames, ",") ~= table.concat(names, ",") then
    -- the stores themselves changed: what they hold now is not to be set against what they held before
    say(#nowNames == 0 and "The stores are gone." or ("The stores changed: now %s."):format(plural(#nowNames, "store")))
  else
    local out, into = {}, {}
    for name, count in pairs(totals) do
      local more = (nowTotals[name] or 0) - count
      if more < 0 then out[name] = -more end
    end
    for name, count in pairs(nowTotals) do
      local more = count - (totals[name] or 0)
      if more > 0 then into[name] = more end
    end
    local gone, came = next(out) ~= nil, next(into) ~= nil
    if gone and came then
      say("Traded. Out: " .. describe(out) .. ". In: " .. describe(into) .. ".")
    elseif gone then
      say("Out: " .. describe(out) .. ".")
    elseif came then
      say("In: " .. describe(into) .. ".")
    end
  end
  totals, names, items = nowTotals, nowNames, nowItems
end
