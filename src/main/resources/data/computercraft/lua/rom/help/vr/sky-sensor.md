# Sky Sensor

A block with no power and no setup: the CC track's item 7. It has no block entity, so CC finds it through the block capability, as with the
Tether Anchor. Read-only, and every reading is of the sky the player could learn by looking: the cloud the sensor sits in (not the
nearest one: finding clouds is the AI's own work), the weather its dimension has, and the Dyson Sphere. On a vessel the cloud is the one at
the vessel's place in the world.

- `getCloud()`: `{ inside, kind, density }`: `inside` is true in a dust cloud, then `kind` is the dust's id (`"void_reclaimer:silicate"`) and `density` 0 to 1; outside every cloud, and anywhere but deep space, only `inside = false` and `density = 0`
- `getWeather()`: `{ state, id, strength, secondsLeft }`: `state` is `"calm"`, `"warning"` or `"active"`; with any weather `id` is its id, `strength` 0 to 1 and `secondsLeft` the seconds until it starts (warning) or ends (active). A calm sky has only `strength = 0` and `secondsLeft = 0`. When the next weather will be picked is not told
- `getDyson()`: `{ satellites, trusses, shellTotal, tier, shellProgress, sunlight, satellitesLaunched, satellitesWorn }`, the same table the Launch Controller's `getSphere()` gives: `satellites` is the live count, `satellitesLaunched` every one ever launched and `satellitesWorn` those that wore out
- `listen()`, `stopListening()`: starts and ends this computer's events from it (see "Events" at the top)

Events, after `listen()`, for the weather of the sensor's dimension (the id is the weather's, such as `"void_reclaimer:ion_storm"`):

- `vr_weather_warning`: the weather's id; it is on its way and the warning has begun (not told for one a listener cancelled)
- `vr_weather_started`: the weather's id; it has started
- `vr_weather_ended`: the weather's id; it has ended, by itself or by the `weather stop` debug command

```lua
local sky = peripheral.wrap("top")
sky.listen()
while true do
  local event, side, id = os.pullEvent()
  if event == "vr_weather_warning" then
    print("coming: " .. id .. " in " .. sky.getWeather().secondsLeft .. " s")
  end
end
```
