## Tools: the guard's refusals point at docs/machine.md, not HANDOFF.md (2026-12-01)
Answers n1201a-d-guard-pointers ("Fix it next").
- **Why:** ten refusal reasons in `tools/claude-mods/reclaimer-guard/hooks/register.ts` ended "(HANDOFF.md)": calling GitHub, a self-killing `pkill -f` or `pgrep -f`, a build or a change in the primary checkout, a second heavy job, and a checkout under a running build. Since 2026-11-28 `HANDOFF.md` holds only the current state, and those machine rules live in `docs/machine.md`, so each refusal sent its reader to the wrong file. Noted on 11-28 and left for a mods PR.
- **What changed:** the ten pointers now say "(docs/machine.md)". Every refusal stays exactly as it was: only the text after the reason's rule changed. The guard goes to 0.6.1.
- **The T14:** its copy of the guard needs the same patch when it is back (the T14's mod sync, by patch over SendMessage).
- **Tests:** the guard's own tests (`claude plugin test`), run by `tools/verify.sh` for a change under `tools/claude-mods/`.
- Mods row: n1201b-da-guard-pointers

## Decisions pending (for the owner)
- None.
