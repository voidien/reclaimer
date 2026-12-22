## 2026-12-21: A Backup Core's name shows once in the goggles and Jade (`core-name-once`)

Found in the survival pass of 2026-12-20: a placed Backup Core read "Core 1", "Core 1", then its charges.

- Create's goggles start every block of ours with "Name: ...", and Jade puts a given name under its title; the core's own lines began with the same name, so it showed twice in both. The core's first line is now the block's name, "Backup Core" (goggles; Jade's title says it), and the given name comes only from those shared lines. No other named block repeats its name.
- Test: `BackupCoreGameTests` (the placing test) checks that neither the goggle lines nor Jade's hold "Core 1".
- Faults (`tools/fault.py`): caught (1 of 1, in the ship that merged this): the given name back as the first line.
- From the same pass, not a bug: health read as "12 / 13" was a misreading of a small screenshot; every shot kept says "12 / 12".

Not seen in a client: a line left out, read by the test; no new text.
