## Three found scripts say "1 door" and "every 1 second" (2026-11-21, `found-plurals`)
Player-read wording, part of the owner's "Start on polishing the content in the mod". Three found scripts built their counts by hand with `%d`, so one door read "Sheltering: 1 doors shut" and an interval of one second read "every 1 seconds"; the other found scripts (`orbit-keeper`, `formation`, `furnaces`, `bridge`, `square`) already say "every 1 second" through a `plural` helper. Now these three do too. Nothing is saved or sent differently, and no script's logic changes.
- **`shelter.lua`:** a `plural` helper (the same four lines as the other scripts'); "Sheltering: 1 door shut", "Clear: 1 door open", "Sheltering: 0 doors shut".
- **`ledger.lua`:** "Looking every 1 second" (its own `plural` was there already).
- **`the-count.lua`:** "The Count: every 1 second".
- **Left as they are on purpose:** `stoke`, `fuel-gauge`, `braking`, `weather-note` and `stowage` are scripts the player is meant to mend (a flaw each); their wording is theirs.
- **Tests:** the strings the tests pinned change with them: `LuaProgramsTest` (the-count's interval line, the ledger's header, and a new `shelterSaysOneDoorInTheSingularAndNoneInThePlural` with one door and none), `CCRealComputerGameTests` (shelter and ledger) and `CCRealTurtleGameTests` (the-count). The three real-computer GameTests pass cold.

Seen to fail (`tools/fault.py`, 2026-11-21): 6 of 6 caught. Put each plural back to the old `%d`-and-"s" line in `shelter.lua`, `ledger.lua` and `the-count.lua` in turn: the three `LuaProgramsTest` tests fail on the shelter, ledger and the-count lines, and the three real-computer GameTests (`aRealComputerRunsShelterShutsTheOpenDoor...`, `aRealComputerRunsLedgerBesideTwoRealChests...`, `aRealTurtleCountsWhatACloudSiphon...`) fail on the same three, so each script is pinned twice.

Not seen in a client: a script's printed line, read in the GameTests' computer windows.
