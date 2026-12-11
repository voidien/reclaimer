## Tools: the solo mod reads /solo +3h sent as a message (2026-12-10, solo-extend-text)

- The owner, 2026-12-10: "That's wild. We need to fix that". `/solo +3h` typed while Claude was working reached Claude as plain text, and `/solo+3h` (no space) was not the `/solo` command at all, so neither extended the stretch. The solo mod (0.3.1) now reads a person's message that is only `/solo +TIME` (a space before the `+` or none, as many spaces after it) in its `prompt.submit` hook as the command: the same `extend` the command runs (now one function), a toast ending "(from your message)", and a line to Claude saying it ran. A message with other words round it is left alone. No refusal changed (`tests/refusals.ts` untouched).
- Tests: `/solo +3h sent as a message (typed while Claude works, or with no space) extends too` (none running: says so; `/solo+3h` and `/solo + 30m` add; words round it do not). All 27 of the mod's tests pass. Faults, both caught: the pattern needing a space; the message path taken out.
- Also here: the 9 answered rows of the Running page (5 Keep, 4 Build it, 2026-12-10) moved to `docs/history/running-decisions-answered.md`.

Mods row: n1210q-da-solo-extend-text

## Decisions pending (for the owner)
- `n1210q-da-solo-extend-text` (tools, decided alone): a message that is only `/solo +TIME` extends the stretch as the command does.

Known issues: none.
