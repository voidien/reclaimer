-- vr: the small helpers Void Reclaimer's programs share. Load it from any program on any computer:
--
--     local vr = require "vr"
--     print(vr.plural(3, "second"))     --> 3 seconds
--
-- It lives in the ROM, so it is read-only; a program that wants a change copies the function it needs. Most found scripts
-- do not call it: each is a file you can read whole and copy to any computer, and the few that call it say so in their
-- comment. (Void Reclaimer's own library: it is not part of CC: Tweaked.)

local vr = {}

--- A count and a word, the word with an "s" unless the count is one: plural(1, "store") is "1 store", plural(2, "store") "2 stores".
function vr.plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

--- A number rounded to a whole one and grouped in thousands: group(1234567.4) is "1,234,567".
function vr.group(n)
  local text = tostring(math.floor(n + 0.5))
  local left = text
  repeat
    text, left = left, left:gsub("^(-?%d+)(%d%d%d)", "%1,%2")
  until text == left
  return text
end

--- A time in seconds as seconds, under a minute, and as whole minutes beyond: howLong(45) is "45 seconds", howLong(150) "2 minutes".
function vr.howLong(seconds)
  if seconds < 60 then return vr.plural(math.floor(seconds), "second") end
  return vr.plural(math.floor(seconds / 60), "minute")
end

--- How much of a whole a part is, as a whole percent: percent(1, 4) is "25%". Nil when the whole is nothing (or less).
function vr.percent(part, whole)
  if not whole or whole <= 0 then return nil end
  return ("%d%%"):format(math.floor(part / whole * 100 + 0.5))
end

return vr
