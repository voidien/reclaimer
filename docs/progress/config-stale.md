## The log names a config value left from an old default (2026-11-19)

The approved idea `n1118c-config-stale` (the owner, 2026-11-19, the ideas page): three times a config file kept a value after its default changed (the spin numbers, `coreChestSlots`, `veinRicherMost`), on the owner's machine too, since NeoForge leaves a value already in the file.

- `ConfigStale` (a mod-bus subscriber): when `void_reclaimer-common.toml` loads, and each time it is reloaded, each option still at an old default that is not today's gets a warning in the log, such as "Config spin.spinThreshold is 0.1, its default before 2026-11-10; the default now is 0.25. Delete its line in void_reclaimer-common.toml to take the new one." `ConfigStale.changed()` lists the old defaults: `spinThreshold` 0.1 and `spinHoldShare` 0.1 (2026-11-10), `coreChestSlots` 27 and `coreChestMaxSlots` 256 (2026-11-11), `veinRicherMost` 2.0 (2026-11-16). A default that changes from now on adds its old value there.
- Only the log, never chat: a player who set a value to the old default on purpose is told on each load and can ignore it.
- Tests: `ConfigStaleTest.aValueLeftAtAnOldDefaultIsNamedWithTheNewOne` and `.everyOldDefaultListedDiffersFromTodays`.
- Seen to fail: 4 of 4 faults caught, by hand through the `fastTest` filter: a default changed back still warned, a value of the player's own warned, a whole number printed as "27.0", an old default listed equal to today's.
- Seen in a real load: the test client started with `veinRicherMost = 2.0` in its file logged "Config asteroids.veinRicherMost is 2, its default before 2026-11-16; the default now is 3. Delete its line in void_reclaimer-common.toml to take the new one." at mod loading.
- Docs: `docs/known-issues.md` (the kept config values: still kept, now named in the log), `docs/design/structure.md`; `docs/approved-ideas.md` drops the row.
