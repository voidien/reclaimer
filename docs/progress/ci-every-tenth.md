## The full CI runs every tenth game-code merge (owner, 2026-11-12)

- The owner's answer: "Every 10 is ok. That allows us to develop faster." `CLAUDE.md` rule 8, `HANDOFF.md`, `docs/testing.md` and `docs/machine.md` say so. As proposed with the question, a merge that touches saved data, chunk handling or a restart test still gets a full run straight away, whatever the count.
- The counter in `HANDOFF.md` is unchanged (0 since faa391d4).
