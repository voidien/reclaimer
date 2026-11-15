-- last-burn
--
-- Saved with the log called "Last Burn". The pilot of a small ship wrote it, and told the children it was a long holiday.
--
-- Every burn I ever made, I kept fuel back for one more: the correction. A ship that spends everything getting there
-- has nothing left for the way back, and I was brought up to believe there is always a way back. In the end there was no
-- port to correct toward, but the rule was a good one. This is the rule, for a turtle with a drill. It tunnels into rock
-- one block at a time, and before each step it counts the steps home, and what the drill burns. When what is left would
-- only just get it out, it turns round, whatever the rock still holds.
--
-- You need: a turtle with a Mechanical Drill (a Drilling Turtle), facing the rock, with fuel in it.
--
-- Use:   last-burn          dig up to 16 blocks in
--        last-burn 40       dig up to 40 blocks in
--
-- It also turns round when its last slot is taken (the bag is as full as it is going to get) or when it meets something
-- it cannot break. It always comes back to where it began, with what it took.

local depth = math.floor(tonumber((...)) or 16)
if depth < 1 then depth = 1 end

if not turtle then
  printError("last-burn: this is not a turtle")
  return
end

local function fuel()
  local level = turtle.getFuelLevel()
  if level == "unlimited" then return math.huge end
  return level
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local reasons = {
  fuel = "fuel for the way out was all that was left",
  full = "its last slot is taken",
  blocked = "something it cannot break is in the way",
}

-- what one block costs the drill, learnt from the first it digs (a drill burns fuel too)
local digCost = 0

local dug, why = 0, nil
while dug < depth do
  -- one step in costs one, and from one block deeper the way out costs one more than from here
  if fuel() < dug + 2 then why = "fuel"; break end
  if turtle.getItemCount(16) > 0 then why = "full"; break end
  if turtle.detect() then
    if fuel() < dug + 2 + digCost then why = "fuel"; break end
    local before = fuel()
    local ok, err = turtle.dig()
    if not ok then
      why = (err == "Out of fuel") and "fuel" or "blocked"
      break
    end
    if before ~= math.huge then digCost = math.max(digCost, before - fuel()) end
    if fuel() < dug + 2 then why = "fuel"; break end
  end
  if not turtle.forward() then why = "blocked"; break end
  dug = dug + 1
end

if why then
  print(("Went in %s and turned round: %s."):format(plural(dug, "block"), reasons[why]))
else
  print(("Went in %s, as far as asked."):format(plural(dug, "block")))
end

local home = 0
while home < dug do
  if not turtle.back() then
    printError(("last-burn: stopped %s from the start"):format(plural(dug - home, "block")))
    return
  end
  home = home + 1
end

local left = fuel()
if left == math.huge then
  print("Back where it started.")
else
  print(("Back where it started, with %s of fuel left."):format(left))
end
