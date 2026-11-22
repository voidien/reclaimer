## `debug jumpmarkat` and `debug jumpplaces clear`: a jump list filled and emptied without flying (2026-11-22, `debug-jumpmark-at`)
`debug jumpmark <player> <name>` marks only where the player is, so a look at the jump list with 32 marks, a far point or a gone mod's dimension meant flying there or editing the save. `debug jumpmarkat` marks any point in any dimension, and `debug jumpplaces <player> clear` empties the list again (`n1120n-debug-jumpmark-at`, "Build it" on the Running page, 2026-11-22; the Omen handed it over, 2026-11-22).
- Closes: n1120n-debug-jumpmark-at

- **`debug jumpmarkat <player> <x> <y> <z> <name>`** and **`debug jumpmarkat <player> in <dimension> <x> <y> <z> <name>`**: a mark at that point, in the player's own dimension or the one named. A whole number is that exact point (not the middle of its block), and `~` is where whoever types the command is. The dimension need not be loaded or even exist now: it is kept as named, as a saved mark of a gone mod's dimension is, and the reply says when no level has it. The rules are the ones a mark made in play has (`JumpMarks.markAt`): a name again moves its mark, a name with nothing left once clean is refused, and past `jump.mostMarks` a new mark is refused, so 32 runs fill the list.
- **`debug jumpplaces <player> clear`**: empties the marks and the known places and says how many. A mark that cannot be read is left as saved (`JumpPlaces.cleared`): the player never sees it, and a debug clear that threw it away would lose a mark a later version can read (extensibility rule 9).
- **Code.** `JumpMarks.markAt` (the old `mark` calls it with the player's own place) and `clear`, `JumpPlaces.cleared`, and the two handlers and the command nodes in `ModCommands` beside `jumpmark`.
- **Docs.** `docs/debug-commands.md`: one table row (`DebugCommandsListedTest`).
- **Tests.** `JumpPlacesTest` (6, one new): a clear empties what the player sees, keeps an unreadable mark and writes it back, and a mark in a dimension no mod has now is kept as named. `JumpDebugGameTests` (1), through the real commands: a far mark at the exact point named in the player's own dimension, a mark in `gone_mod:hollow`, `~ ~10 ~`, names that start like the command's own words (`in the dark`, `at the dock`), the old `jumpmark` still taking `at home`, a name of only a formatting code refused, the list filled to `jump.mostMarks` and the next refused though a name again still moves its mark, and `clear` emptying the marks and a made-up known place, after which a new mark is taken.

Seen to fail (`tools/fault.py`, 2026-11-22): 13 of 13 caught, each by the message that names it.
- the mark takes the player's own dimension in `JumpMarks.markAt`, or the handler always uses it: "the mark in the gone dimension reads void_reclaimer:deep_space (1.0, 2.0, 3.0)" (GameTest);
- `here(player)` in place of the point: "the far mark is at (444000.5, 80.0, 0.5) …, not exactly 1000000…" (GameTest);
- the mark is not stored: "the far mark is not there" (GameTest);
- a position moved half a block, as a centred `vec3(true)` would: "the far mark is at (1.000000005E8, 5.0, -6.5) …" (GameTest);
- `clear` reads and does not clear, or `cleared()` returns the list as it is: "clear left 32 marks and 1 known places" (GameTest) and "the list the player sees is empty after a clear" (unit);
- `cleared()` throws away a mark that cannot be read: "a mark that cannot be read is kept as saved … expected: <["not a mark"]> but was: <[]>" (unit);
- `cleared()` keeps the known places: "clear left 0 marks and 1 known places" (GameTest) and the unit test;
- the empty-name check off: "a name with nothing left once clean was taken, or the list changed: 6 marks" (GameTest);
- the limit off by one: "a mark past the most was not refused" (GameTest).

Not seen in a client: the jump list screen with a full list of marks or a mark in a gone dimension (this is the command that lets it be looked at); the tests read the places the server keeps.

## Decisions pending (for the owner)
- `t1122c-jumpmarkat-choices` (taken, not asked): **the position form is its own command, `jumpmarkat`**, and not an `at` form of `jumpmark` as the idea wrote it. A literal `at` after the player would be taken as the word and never as the start of a name, so a mark called `at the dock` (a plausible test name) could no longer be made with the old command; the new one changes nothing for the old. **`clear` leaves a mark that cannot be read**, which the player's list never shows, and takes every mark and known place that it does show. **A dimension no level has is accepted** and said so in the reply, since the point of the form is a gone mod's dimension. The default taken is to keep all three; say if the form should be a sub-word of `jumpmark`, or `clear` should empty the unreadable marks too.
