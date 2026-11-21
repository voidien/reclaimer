## `relic build skiff` and `weather start ion_storm` read a bare id as ours (2026-11-21, `bare-debug-ids`)
Found in the first-hour pass, part 4 (the owner's briefing of 2026-11-21). `relic near` prints designs bare ("skiff (ship) at ..."), but `relic build skiff` answered "No design minecraft:skiff": Minecraft reads a bare id as its own. `weather start ion_storm` did the same. `milestone grant`, `hint show`, `artifact` and `dust set` already fell back to ours, each in its own lines.
- **`command/BareIds.ours(id, known)`** (pure): an id typed bare is ours when no `minecraft` id of that name is known and ours is; one known as typed, one naming another mod, or a name nothing knows stays as typed, so a failure names what was typed. `relic build` and `weather start` use it. The four older fallbacks are left as they are (a refactor for its own PR, if wanted).
- `docs/debug-commands.md`: both rows say a bare id is ours.

Tests: `BareIdsTest` (unit, new): a bare name only ours knows; an id known as typed, vanilla's own winning over ours; a typo and another mod's id kept.

Not seen in a client: the two commands' answers, read through `BareIds` in the unit test; seen to fail before the change in the first-hour pass ("No design minecraft:skiff", "No such weather: minecraft:ion_storm").
