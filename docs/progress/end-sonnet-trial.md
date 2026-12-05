## Docs, the trial of cheaper agent tiers ends: tool builds move to Opus medium (2026-12-05, end-sonnet-trial)
- **The owner's word (2026-12-05):** "Let's end the trial", after the spend review of 12-04/05 (`agent-spend-rules`).
- **The result.** The build tiers failed two of the trial's undo measures. 8 fix-up merges named the 8 Sonnet-high tool builds (undo at 2), and the two checks a branch found more than 3.3 problems on most of them. Among those were 4 real must-fix problems.
- **Now.** Tool, test, docs, debug-command and kit-restyle builds run on Opus medium. The lookup and record tiers met every measure, so they stay on Sonnet medium, no longer on trial.
- **Files.**
  - `docs/agent-tiers.md`: the table, the spawn example, and the trial section, which now records the end.
  - `CLAUDE.md`: the tier-tag example.
  - `HANDOFF.md`: the trial's date.
- **Not seen in a client:** docs only.

## Decisions pending (for the owner)
- None.
