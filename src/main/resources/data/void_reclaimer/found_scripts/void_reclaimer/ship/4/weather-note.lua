-- weather-note
--
-- Saved with the log called "The Rain", beside shelter: the same hand, on a dull night, when the sky was the only thing left to
-- keep an eye on. It was meant to say, in a line, what the weather was doing. It says there is no Sky Sensor, every time, and
-- there is one on the wall behind me. I typed the sensor's name from memory the week we put it up, and I have been sure ever
-- since that I had it right. You can read it better than I can.
--
-- What it was for: say the weather in plain words. Calm, or what is coming and how soon, or what is here and how long it
-- will stay.
--
-- You need: a computer beside a Sky Sensor, or joined to one by a wired modem.
--
-- Use:   weather-note
--
-- If it tells you there is no Sky Sensor and you can see one, believe it a little less. Read the name it looks for, one
-- letter at a time. A name in this game is written the way the game writes it.

local sky = peripheral.find("void_reclaimer:sky-sensor")
if not sky then
  printError("weather-note: no Sky Sensor found. Put this computer beside one, or on its wired network.")
  return
end

-- "void_reclaimer:ion_storm" is told as "ion storm".
local function name(id)
  return (tostring(id):gsub("^[^:]*:", ""):gsub("_", " "))
end

local function span(seconds)
  seconds = math.floor(seconds + 0.5)
  if seconds < 90 then
    return seconds .. (seconds == 1 and " second" or " seconds")
  end
  local minutes = math.floor(seconds / 60 + 0.5)
  return minutes .. " minutes"
end

local weather = sky.getWeather()
if weather.state == "calm" then
  print("Calm: nothing in the sky.")
elseif weather.state == "warning" then
  print(("Warning: %s in %s, strength %d%%."):format(name(weather.id), span(weather.secondsLeft), math.floor(100 * weather.strength + 0.5)))
else
  print(("%s is here for %s more, strength %d%%."):format(name(weather.id):gsub("^%l", string.upper), span(weather.secondsLeft), math.floor(100 * weather.strength + 0.5)))
end
