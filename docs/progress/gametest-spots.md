## Rule: only game code counts toward the full CI (owner, 2026-11-12)

The owner's answer of 2026-11-12: a merge that touches only tests (`gametest/`, `gametest_pack`, `src/test`), tools or docs no
longer counts toward the full CI after every fifth merge. `CLAUDE.md` rule 8, `HANDOFF.md` and `docs/testing.md` say so.

## Decisions pending (for the owner)
- **Full CI every tenth game-code merge instead of every fifth?** The owner asked on 2026-11-12 whether the number can go past 5.
  My recommendation was 10, with a full run forced by any merge that touches saved data, chunk handling or a restart test
  (nine full runs in the last stretch found nothing; both colliding tests were caught by the local verify). Not answered yet:
  it stays at five until the owner says a number.
