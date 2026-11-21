-- stoke
--
-- Saved with the log called "The Furnaces", beside furnaces: the same stoker, on a night when the bellows were worked by hand and somebody had to count.
--
-- A furnace wants so many strokes to come up to heat and so many to stay there, and the man on the lever loses count at
-- forty and starts again from a number that feels right. I wrote this to keep the count for him. Each time a signal comes on
-- beside the computer, a lever thrown, a button pressed, a plate stepped on, that is a stroke: it says the number and which
-- side it came from. I tried it that night and it counted well. Then it stopped on me, every time, after a few seconds, with
-- a line the machine would not explain. I never learned what it was too long for. I was needed at the furnace.
--
-- What it was for: keep the count of the strokes. It looks at all six sides of the computer. A side that was off and is on is
-- one stroke ("Stroke 7, from the left."). A side that is already on when it starts is not one.
--
-- You need: a computer, and a redstone signal that comes and goes at one of its sides.
--
-- Use:   stoke        count strokes until you hold Ctrl+T
--        stoke 40     count forty strokes, then say so and stop
--
-- If it stops with "Too long without yielding", it was not the lever's fault and not the signal's. Everything else in the
-- book waits for something to happen; look at how this one waits. The machine will tell a program when a signal has
-- changed, if the program asks it to.

local limit = tonumber((...))
if (...) and (not limit or limit < 1 or limit ~= math.floor(limit)) then
  printError("Use: stoke [strokes]")
  return
end

local sides = redstone.getSides()

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

-- Which sides have a signal on right now.
local function look()
  local on = {}
  for _, side in ipairs(sides) do
    on[side] = redstone.getInput(side)
  end
  return on
end

local was = look()
if limit then
  print(("Stoke: counting %s. Hold Ctrl+T to stop."):format(plural(limit, "stroke")))
else
  print("Stoke: counting strokes. Hold Ctrl+T to stop.")
end

local count = 0
while not limit or count < limit do
  local now = look()
  for _, side in ipairs(sides) do
    -- A side that is on and was not on at the last look is one stroke.
    if now[side] and not was[side] and (not limit or count < limit) then
      count = count + 1
      print(("Stroke %d, from the %s."):format(count, side))
    end
  end
  was = now
end

print(("Done: %s."):format(plural(count, "stroke")))
