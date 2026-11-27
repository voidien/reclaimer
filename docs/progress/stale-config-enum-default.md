## stale-config-enum-default: a named-choice option's default is in the stale-config snapshot (2026-11-27)

From the known-issues sweep of 2026-11-27. `ConfigStale` warned of a number or a yes-or-no an old config file kept from an old default, and `ConfigStaleTest`'s snapshot held those two kinds; an option that is one of a fixed set of names (an enum; `link.shellPrices` is the only one) was on no list. Now `ConfigStale.changedEnums` (empty today) is read at load and reload like the other two, the snapshot holds `link.shellPrices=PARTS`, and the test names the `ChangedEnum` entry to add when such a default changes.

- `ConfigStale`: `ChangedEnum`, `changedEnums`, a `warning` for names.
- Tests: `ConfigStaleTest.aNamedChoiceIsHeldInTheSnapshotAndAChangedOneAsksForItsEntry`, `aNamedChoiceLeftAtItsOldDefaultIsNamedWithTheNewOne`; the snapshot walk takes enum defaults.
- Docs: the known-issues line now covers only a string or list option.

Faults caught: 2 of 2 (the warning for a name no longer skips a default changed back: `aNamedChoiceLeftAtItsOldDefaultIsNamedWithTheNewOne`; the snapshot loses its `link.shellPrices` line: "link.shellPrices is not in config_defaults.txt: add the line link.shellPrices=PARTS").

Not seen in a client: a log warning and a unit test; nothing a player sees changes while no enum default has changed.

Known issues: none new.
