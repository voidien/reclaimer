## UI 1.3a: hints as data (2026-11-06)
The first of three PRs for step 1.3 of the UI plan (`docs/design/ui.md`), one-time hints: a small kit card above the hotbar the first time something becomes true, naming the bound key. This one is the data and the registries; nothing shows yet. 1.3b adds the server check, the seen list, the event and the payload; 1.3c draws the card and keeps each hint in the Logs.
- **`void_reclaimer:hint`**, a synced datapack registry (`api.hint.Hint`): `when` (a condition id; a bare name is ours), optional `until` (done: the card goes, and it is never shown if this is already true), `after` (a milestone first), `order` (default 100), `seconds` (default 20, 1 to 600), `title` and `text` (defaults `hint.<ns>.<path>.title` and `.text`).
- **`void_reclaimer:hint_condition`**, a code registry (`api.hint.HintCondition`, `boolean test(ServerPlayer)`). Built in (`hint/HintConditions`): `always`, `thrusting`, `dust_sensor_fitted`, `tool_fitted`, `tethered`, `low_power`.
- **Five built-in hints** (`hint/BuiltinHints`, written by datagen), each text naming its keys as keybind components:
  - `flight`: after the boot, until the first thrust, 30 s. "Thrusters online / W A S D thrust along my view, Space and Left Shift up and down. Let go and the dampener stops me; Z switches it off."
  - `dust_sensor`: a Dust Sensor fitted. "B sends a pulse. Its echo gives a rough heading to the nearest cloud, and how strong it is."
  - `tool`: any tool fitted. "A tool works from an empty hand. Hold Left Alt to choose which tool is active."
  - `tether`: clipped to an anchor. "I can drift a little way before the line pulls me back. Far from it, hold G to be reeled home."
  - `low_power`: low power mode. "Thrusters, tools and the Replicator are offline until I recover. Sunlight recharges me; in the dark a trickle still does."
- `docs/design/extension-points.md` lists both registries; `docs/design/structure.md` has `hint/` and `api/hint`.
- **Tests:** `HintTest` (off the `fastTest` list, as text components need the game; a bare condition is ours, every field reads, defaults, a 0 s card refused, default lang keys from the id, each built-in hint names a built-in condition and has its lang lines); `BoundKeysInTextTest` now checks hint texts' placeholders and keybinds too.

**Test checklist:** nothing to see in the game yet (1.3c draws the card). `./gradlew test --tests '*HintTest'` and `./gradlew fastTest --tests '*BoundKeysInTextTest'` pass; a world loads with the new registry (`/void_reclaimer` commands still work, no registry error in the log).

Fault-checked: a bare `when` read as `minecraft:`, a 0 s card allowed and a missing lang line each fail `HintTest`; a key argument dropped from `flight.json` fails `BoundKeysInTextTest`.
