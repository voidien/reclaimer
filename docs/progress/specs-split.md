## ModuleStats: the utility specs split off (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (specs-split). `ModuleStats`'s codec was full at sixteen fields, so the next module spec had nowhere to go. The seven utility specs (afterburner, lander, deflector, air filter, ion shield, stabiliser, Mag Boots) are now one nested record, `ModuleStats.Utility`, read and written by a map codec: in data each is still a key of the module itself, so no datapack, item or save changes. `ModuleStats` keeps `afterburner()` and the rest, so no caller changed. Room now: nine more utility specs, six more fields on the module.

- Files: `api/body/ModuleStats.java`, `BodyStatsTest.utilitySpecsStayKeysOfTheModuleItself`, `docs/design/extension-points.md`.
- No new GameTest: the module GameTests (Mag Boots, afterburner, lander and the rest) read their specs from data through this codec.
