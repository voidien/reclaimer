## The Dust Sensor's hint names the scanner key (2026-11-21, `sensor-hint-scanner`)
Found in the first-hour pass, part 1 (the owner's briefing of 2026-11-21: the first hour in a client, small fixes as small PRs). The hint "Dust Sensor online" named only B, the pulse. N, the cloud scanner, is on at first, so a player who pressed it by chance had nothing to say how to get the clouds' outlines back, short of the item's tooltip.
- **The text:** "B sends a pulse. Its echo gives a rough heading to the nearest cloud, and how strong it is. N shows or hides the outlines of clouds near you." The key is the bound one: `BuiltinHints` gives the hint `key.void_reclaimer.cloud_scanner` after `sensor_pulse`, and the generated `hint/dust_sensor.json` carries both.
- `docs/design/world-and-dust.md`, "Cloud scanner", says so.

Tests: `HintTest.theDustSensorHintNamesThePulseAndTheScanner` (unit, new): the hint's text names both keys, pulse first. Fault-checked: with the generated file naming the pulse twice, it fails.

Client look: (2026-11-21, w21, world vrtest, 1280 x 720 at GUI scale 3) `hint show @s dust_sensor`: the card is four lines under its title, right of the crosshair and clear of the hotbar and the chat.
