## UI 2.2c: reduce flashing (2026-11-06)
The third part of step 2.2 of the UI plan, HUD and Comfort options (`docs/design/ui.md`, "Config").
- **The option:** `hud.reduceFlashing` in the client config, off by default. On, the HUD's blinking warnings are steady: the health bar is red all the time below a quarter, the empty energy cells are red all the time at low power, and the lost signal's countdown stays on screen. The static of a weak link or an ion storm keeps one still pattern instead of a new one every tick, still denser the weaker the signal.
- **How:** `client/hud/Flashing` holds the blink and the static's seed as pure functions, read by `HealthBarLayer`, `EnergyBarLayer` and `StaticLayer`.
- **Not covered:** a wreck's distant blink (`RelicBeaconRenderer`, a second's fade once in 5 seconds), the holograms' flicker (85 to 100% brightness) and a body's Running Lights. The first two are slow fades; Running Lights blink in a pattern the player chose by fitting them, read from data (`LightPattern`), so a pattern could flash fast: an idea for the owner below.
- **The owner's rule** (`docs/design/ui.md`, "Style guide": motion only for meaning, and it obeys reduce flashing) has nothing else to cover yet: there is no boot animation or alarm.
- **Test:** `FlashingTest` checks a warning blinks, shows all the time with less flashing, and the static keeps one seed; with `shown` ignoring the option it fails ("a warning reduced to steady shows at tick 5"). Not seen in the client: a blink needs shots timed apart.

## Ideas for the owner
- **Reduce flashing could also steady Running Lights:** their patterns come from data, so a datapack pattern could strobe. With the option on, a body's lights could hold their brightest level. Not built: it changes how a part the player chose looks.
