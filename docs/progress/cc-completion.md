## 2026-11-15: Tab completion for `vr` and `mine` (CC track item 13)
**Landed on the owner's yes (2026-11-15, the briefing of the 8-hour stretch: "Merge it after verify").** It was the T14's own idea, not on the owner's CC list (workflow rule 10), so it waited for that yes. What was run before landing: `./gradlew fastTest` and the real-computer GameTests (`tools/gametest.sh main CCRealComputer`), all passed, before main's `bridge` was merged in; after it, two faults in the autorun file (`vr mine`'s directions, and `status` dropped from `vr`'s commands), both caught, by `LuaProgramsTest` and by `aRealComputerCompletesVrAndMineWithTab` (so both ran on the merged tree). `tools/ship.sh` runs `tools/verify.sh` on the merged tree.

CC runs every file in the ROM's `autorun` folder once as a computer starts, after its own completions are set. `data/computercraft/lua/rom/autorun/void_reclaimer.lua` sets two: `vr` completes its command (`survey`, `vessels`, `dock`, `mine`, `status`, `help`) and, after `vr mine`, the way the turtle faces; `mine` completes `north`, `east`, `south` and `west` after its first word. Each gives the rest of the word and a space, as CC's own completions do. `survey`'s word is not completed (any word in an ore's name).

- **Tests:** `LuaProgramsTest` (four: the paths set, `vr`'s commands, `vr mine`'s directions and nothing for the other commands, `mine`'s directions after its first word), `ShippedProgramsTest` (the commands completed are the ones `vr` runs, and `help`; the programs named are in the ROM), `CCRealComputerGameTests.aRealComputerCompletesVrAndMineWithTab` (a real computer boots, and its own shell's `shell.complete` answers with what the autorun file set).
- `help/vr.txt` says so.

## Decisions pending (for the owner)
- None: the owner said yes at the briefing. `survey`'s word stays uncompleted (it is any word in an ore's name).

## For the next fold
- Remove the bullet "Tab completion for `vr` and `mine` is parked on the branch `cc-completion`" from `PROGRESS.md`'s "Ideas for the owner": the owner answered it, and a PR does not edit `PROGRESS.md` (the guard hook), so the fold PR takes it out.
