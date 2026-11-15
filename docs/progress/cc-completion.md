## 2026-11-15: Tab completion for `vr` and `mine` (CC track item 13; PARKED on its branch, not landed)
**This branch is built and checked but not merged: it is the T14's own idea, not on the owner's CC list (workflow rule 10), so it waits for the owner's yes.** To land it: `tools/ship.sh` from this branch.

CC runs every file in the ROM's `autorun` folder once as a computer starts, after its own completions are set. `data/computercraft/lua/rom/autorun/void_reclaimer.lua` sets two: `vr` completes its command (`survey`, `vessels`, `dock`, `mine`, `status`, `help`) and, after `vr mine`, the way the turtle faces; `mine` completes `north`, `east`, `south` and `west` after its first word. Each gives the rest of the word and a space, as CC's own completions do. `survey`'s word is not completed (any word in an ore's name).

- **Tests:** `LuaProgramsTest` (four: the paths set, `vr`'s commands, `vr mine`'s directions and nothing for the other commands, `mine`'s directions after its first word), `ShippedProgramsTest` (the commands completed are the ones `vr` runs, and `help`; the programs named are in the ROM), `CCRealComputerGameTests.aRealComputerCompletesVrAndMineWithTab` (a real computer boots, and its own shell's `shell.complete` answers with what the autorun file set).
- `help/vr.txt` says so.

## Decisions pending (for the owner)
- **Land it?** Say yes and the branch ships as it is. The other way: leave `vr` and `mine` without completion, as the answered Running-page row ("the vr command: old names kept ... no library or tab completion yet") left them.
