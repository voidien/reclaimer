# Found scripts

Built by `python3 tools/found_scripts.py` from the scripts; do not edit by hand (`--check`, run by `tools/verify.sh`, fails when it
is stale). The old programs the earlier AIs left (CC track item 11, `docs/design/ships-and-stations.md`), each on the disks of its kind
once its log is decoded. The kind, log and program come from the file's place, the log's title from the script's lore comment, and
the bug from the name of its side-by-side test in `LuaProgramsTest` (`<program>IsBrokenOnPurposeBy<TheBug>And...`). What
each one does and takes: `docs/CC_PERIPHERALS.md`, "Old programs".

24 scripts, 10 of them broken on purpose, for the player to mend.

| Kind | Log | Program | Broken on purpose | The bug |
|---|---|---|---|---|
| mind | 1 "Advisory" | `advisory` | no | |
| mind | 2 "Handover" | `roll-call` | no | |
| mind | 2 "Handover" | `stock` | yes | an ipairs that stops at the first empty slot |
| mind | 3 "Watch" | `orbit-keeper` | no | |
| ship | 1 "The Count" | `short` | yes | a typed number kept as text |
| ship | 1 "The Count" | `the-count` | no | |
| ship | 2 "The Furnaces" | `furnaces` | no | |
| ship | 2 "The Furnaces" | `stoke` | yes | a loop that never waits |
| ship | 3 "The Forest Trade" | `ledger` | no | |
| ship | 3 "The Forest Trade" | `worth` | yes | a typo in the last line |
| ship | 4 "The Rain" | `shelter` | no | |
| ship | 4 "The Rain" | `weather-note` | yes | a misspelt type |
| ship | 5 "The Lots" | `bridge` | no | |
| ship | 5 "The Lots" | `share` | yes | a local that hides the total |
| ship | 5 "The Lots" | `square` | no | |
| ship | 6 "Last Burn" | `braking` | yes | a unit slip |
| ship | 6 "Last Burn" | `formation` | no | |
| ship | 6 "Last Burn" | `fuel-gauge` | yes | a function read not called |
| ship | 6 "Last Burn" | `last-burn` | no | |
| ship | 7 "Manifest" | `desk` | yes | a wrong event name |
| ship | 7 "Manifest" | `dispatch` | no | |
| ship | 7 "Manifest" | `manifest` | no | |
| ship | 7 "Manifest" | `rota` | no | |
| ship | 7 "Manifest" | `stowage` | yes | an off by one |
