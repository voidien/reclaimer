## 2026-11-19: tools/ci_reset.py sets the full CI's count back
**What:** the approved idea `n1119c-ci-reset-own-pr` (the owner's yes, briefing of 2026-11-19).
- Closes: n1119c-ci-reset-own-pr

**Why:** after the full CI on bbc9bca3f went green, setting the counter back rode in the end-of-stretch PR. For hours `tools/ship.sh` kept adding to main's old number (it read 32 when the true count was 10), and the tenth merge had to be found from git by hand.

**Built:**
- `python3 tools/ci_reset.py HASH SECONDS MACHINE [WHAT]`, run after a green run in a checkout branched from `origin/main`:
  - rewrites `HANDOFF.md`'s "**Full CI** last ran green on ..." with this run;
  - sets "Code merges since: N.", N being the game-code merges on main's first-parent line after HASH (`tools/ci_due.py`'s rule: `src/main` and `src/generated`, less the GameTests and their pack), counted from git;
  - puts the run in front of `docs/testing.md`'s record of runs;
  - refuses a hash not on `origin/main`, and one the record already starts with.
- Then the two files ship as a PR of their own; `tools/ci_due.py --land` already keeps a branch's lower count as its own step.
- Docs: `docs/testing.md` "Setting the count back", `docs/debug-commands.md`. `tools/verify.sh` runs its test when the tool or `ci_due.py` changes.

**Tests:** `tools/test_ci_reset.py` (a throwaway repository): the run written in both places and only game-code merges counted (docs-only and GameTest-only merges are not); a run on main now sets the count to 0; a hash off main and a second run are refused; bad arguments get the usage line.

Seen to fail (by hand, each change put back after): GameTest-only merges counted ("Code merges since: 3", wanted 2); no check that the hash is on main (the off-main hash was taken); no check for a run already recorded (written twice). Counting plain commits as well as merges was not caught, as main's first-parent line is all merges; the tool now counts any game-code commit there, which the rules never make outside a merge.

Not seen in a client: a tool.
