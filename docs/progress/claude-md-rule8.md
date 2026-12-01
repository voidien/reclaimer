## Docs: CLAUDE.md rule 8 keeps the rule, and its CI timing moves to docs/testing.md (2026-12-01)
Answers n1201a-d-claude-md-room ("Move rule 8's CI timing to docs/testing.md").
- **Why:** CLAUDE.md was 26,652 characters against `ContextSizeTest`'s 27,000, and both the decide-and-log trial (ends 12-04) and the away-work terms (end 12-05) will need new wording soon. Rule 8 alone was 1,716 characters, most of it the full CI's timing, which `docs/testing.md` "CI" also covers.
- **What changed:**
  - Rule 8 now holds the rule itself: a branch merges once `tools/verify.sh` passes; the full set runs on `main` after every tenth game-code merge, and sooner after a saved-data, chunk or restart-test merge (`tools/ci_due.py --status`); a red `main` gets a follow-up PR next; a flaky test gets a root-cause fix. It points at `docs/testing.md`, "CI" for the rest.
  - The timing details move to a new bullet in `docs/testing.md`, "CI", word for word but for the pointers: the hour and five-merge window, which machine runs it, the overdue ceiling, who reads the result, and the shuffled order.
  - The owner's dates stay where they were.
- **Size:** CLAUDE.md goes from 26,652 to 25,855 characters (797 freed).
- **Tests:** `fastTest`, since CLAUDE.md is a rule file (`ContextSizeTest`).

## Decisions pending (for the owner)
- None.
