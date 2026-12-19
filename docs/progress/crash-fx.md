## Ships: crash-fx, a crash's crunch and debris (2026-12-18, crash-fx)

PR 1 of the crash plan (`docs/design/ships-and-stations.md`, "Crash damage: the feel, the warning and the Repair Bay"; the owner's answer: a crunch scaled to the speed, and debris particles).

- `ship/CrashFx`: hears `ShipCrashEvent` last and uncancelled. Each hit plays one crunch (`void_reclaimer:crash_crunch`, subtitle "Hull crunches") for each 8-block cube it reaches, at most 6 a server tick, louder and deeper the harder the hit: the hit's severity runs from 0 at `crash.safeSpeed` to 1 at `crash.morePast` (volume 0.5 to 1.2, pitch 1.1 to 0.65). A block the hit cracks throws block debris (3 to 12 particles of its own block), 240 a server tick in all. A block the hit breaks throws none: vanilla's break event (2001) already plays its sound and particles, and Sable sends it to the players near the vessel and shows it on the hull (`plot/PlayerListMixin.broadcast`, `particle/*`, read with javap). Both go out at the block's own place, the vessel's plot, which Sable carries to the hull. No packet, saved data or config.
- Sound: `ModSounds.CRASH_CRUNCH`, a placeholder of two vanilla stand-ins (a zombie on an iron door, an anvil landing, pitched down) until real audio exists.

Tests: `CrashFxTest` (severity, volume and pitch, debris, the budget, the crunch cells); GameTest `CrashFxGameTests` (a break crunches with no debris, a crack beside it shares the crunch and throws debris, a hit on 169 blocks stays within both budgets).
Faults: see the ship's fault run.
Not seen in a client: to look at and listen to with the stretch's batch client look.
Placeholder: the crunch sound (vanilla stand-ins).
Left: nothing.

## Decisions pending (for the owner)
- (n1218k-da-crash-fx-tuning) A crash's crunch and debris: one crunch an 8-block cube a hit, 6 a tick at most, volume 0.5 to 1.2 and pitch 1.1 to 0.65 from the safe speed to `crash.morePast`; 3 to 12 debris particles a cracked block, 240 a tick; broken blocks keep vanilla's own break effect only. Decided alone (sound and look, no gameplay effect).
