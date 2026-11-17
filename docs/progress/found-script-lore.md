## 2026-11-17: `found-script-lore`, the lore comments of the old scripts pinned (CC track, item 11)
The approved `n1113v` item "the lore comments written for each wreck" (item 11: "the lore lives in the code: comments and notes by the AI that wrote it, its name and era, matching the wreck it came from"), the third item of the Omen's build order for the stretch. A unit test and docs, no Java in the game and no Lua.

- **What was found.** The lore comments are already written. All sixteen found scripts (ship logs 1 to 7, mind logs 1 to 3) open with their own name and a header in the writer's voice: "Saved with the log called "Last Burn". The pilot of a small ship wrote it, and told the children it was a long holiday." Every log a wreck can give has at least one script, so there was no wreck without its story to write. What was missing was a check: the log a script says it was saved with and the folder it sits in could drift apart (a log renamed, renumbered, a file moved) and no test would notice.
- **What was built.** `FoundScriptsLoreTest` reads every file in the found-scripts folder: its first line is `-- <its own file name>`, its second is `--`, and its third says `Saved with the log called "<title>"`, where the title is the one of the log its folder names (the kind and order from `FoundScripts.parse`, the title from `Milestones`' `relicLog` calls and the lang provider). A file in a folder that is no log is also a failure. Both are read from the source text, as `FoundScriptsShippedTest` reads the peripherals, so the test needs no game classes.
- **Fault check.** `tools/fault.py` on five faults (a script naming a wrong log, one with a changed word in its third line, a log renumbered in `Milestones`, a log renamed in the lang provider, a script with a wrong first line): all five were caught, each by `FoundScriptsLoreTest` alone (one or two of its tests failing).
- Not seen in a client: no player text changes.

### Decisions pending (for the owner)
- **What "lore comments for each wreck" meant.** Default: each script's header is the lore, one per log, and all sixteen have it, so the item was a missing check and not missing writing. If it meant a note for each wreck design (the escape pod, the comms buoy, the cargo section and the code-built shapes), which have no log of their own, that is a different build: a note item or a log in a design's loot. Not built; say if you want it.
- **No rule that every log must have a script.** Default: the test only checks the scripts that exist, so a new log with no script is allowed (a datapack's logs never have one). A rule that each built-in wreck log carries a script would be one more test.

### Ideas for the owner
- None.
