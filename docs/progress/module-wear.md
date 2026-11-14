## Module wear: modules gain a condition, G-force wears them, a repair mends them (2026-11-13)
The owner's answer on the Running page (`n1113v-gforce-frame-parts`, "the whole thing, reviewed"): a module now has a condition of its own, saved with the body, and G-force's harm wears it as it wears a section.

- **Saved:** the same `void_reclaimer:condition` item component sections use, on the module's item, so there is no codec or format change and a save from before loads with every module new.
- **Harm:** `body/GForceBodyHarm` wears the frame first, then the other sections and every module (the frame's own too) in one random order drawn each tick, each only down to half its condition (`Wear.room(player, mount)`, `Wear.addAll(player, sections, modules)`, wear gathered per mount in 1% steps as a section's is). A crash with `crash.wearsFirst` on goes through the same harm. Thrust and tool use still wear the section only.
- **Effect:** below half a module loses effect as a section does, and its section's loss counts with it: `Wear.effect(body, mount)`, the two efficiencies multiplied, is a module's weight in the body's stats (`Bodies.compute`) and the gate for a lander, mag boots, an ion shield, a deflector, an air filter and an uplink (0 when either is worn right out). G-force alone never takes a module below half, so the loss shows only from other wear (an addon, `wear <player> <condition> modules`), as the owner asked it built anyway.
- **Repair:** a section's repair (the Body tab, `Bodies.repair`, or a Repair Arm) mends the section and the modules on it, at the sum of their costs (`Wear.lowest`, `Wear.mended`, `Wear.repairCost(recipes, body, socket)`); the repair packet is unchanged. A Repair Arm takes a socket whose only wear is a module as worn.
- **Seen:** the Body tab shows the socket's lowest condition and the full cost, a worn module's own condition in its slot's hover; the assembly view tints a worn module's marker; the body's wear tint (`BodyRenderer.showWear`) covers modules.
- **Debug:** `wear <player> <condition>` sets every module too; `... sections` or `... modules` only one kind (docs/debug-commands.md).

Tests: `ModuleWearGameTests` (a thruster at a quarter gives seven eighths of its thrust, at half all, worn out none; a repair mends the modules on that section only, at the module's cost, and a section and its module both worn at the two costs together; a Repair Arm finds a module worn on a sound section), a worn-out module on a sound section in the gate tests (RCS jets, gyros, the landing module, the ion shield, the uplink), `CrashGameTests.platingSoaksUpAHit` (worn-out plating leaves the health under plating as it was), and `GForceGameTests.aLoadOverTheHeldLimitWearsTheFrameFirst` (modules untouched while the frame has room) and `harmPastTheFrameWearsTheOtherSectionsThenHurts` (modules counted in the room and left at half).

Reviewed by the reviewer agent (saved data and gameplay): nothing serious. Its fixes are in: the API and config text now says "sections and modules"; worn plating comes off `Bodies.healthUnderPlating` as it does off the body's health (it was taken at full before, a section's wear included); the Body tab works out a repair's cost only when the body or the section changes, and the wear reads no longer copy items each frame.

## Known issues
- `Wear`'s gathered wear (`GATHERED`, and now `GATHERED_MODULES`) is kept per player and never cleared, as before: under 1% of a part's condition each, so a part swapped out loses at most that.
- `Wear.lastThrust`, the rule that use never wears the last thrusting section right out, reads section condition only: a thruster module worn to 0 (only an addon or the debug command can do that) is not counted, and the limping rule still keeps the body moving.

## Decisions pending (for the owner)
- `n1114b-module-no-resistance`: a module has no wear resistance of its own; it takes every amount, times its relic's wear stat. Other way: a `wear_resistance` field in module stats, as sections have (a data change for datapacks).
- `n1114b-repair-per-section`: repair stays per section and mends the modules on it together, at the summed cost; no separate button per module. Other way: a Repair line per worn module in the Body tab (a new packet).
- `n1114b-module-wear-gforce-only`: only G-force (and a crash with `crash.wearsFirst`) wears modules; thrust and tool use still wear the section, as before. Other way: a thruster module wears with thrust, a tool module with use.
- `n1114b-module-room`: every fresh module is as much G-force room as a section with no resistance (half its share of the health under plating), so cheap modules such as Running Lights soak G-force up like armour and a Ship's buffer about doubles. Default: as built. Other way: weight a module's room by its mass or its recipe against its section's, or cap a socket's modules at a share of the section's room. `crash.wearsFirst` is off by default, so crashes are unchanged either way.

## Ideas for the owner
- A `wear get <player>` readout: each part's condition, its wear rate and its G-force room, to tune wear without reading the Body tab part by part.
- A "Condition 63%" line on any worn part item's tooltip: a removed worn module won't stack with new ones and shows no reason why.
- A `TestPlayers` helper that wears every part, sections and modules, to a condition, for tests that need a worn body.
