## Docs: the full CI runs on the GitHub mirror (2026-12-09, ci-on-github)

- The owner, 2026-12-09: "I want to move the full ci to GitHub, as I think that will allow faster development." Workflow rule 8 now says the full set runs on the GitHub mirror's Actions on every code push to `main`, read with `python3 tools/ci_gh.py` (gh-ci-record), and that its green run is recorded (`--record`) when `tools/ci_due.py` says a run is due; the count, the ceiling and the record are unchanged. CLAUDE.md is 258 characters shorter (the Small PRs, Before every merge, T14 and stretch-status lines follow).
- `docs/testing.md`, "CI": a new first bullet on how it runs now: read it, record a due one, start one when none holds the due merges (`--start`), a red one and its seed run again here; `tools/ci-local.sh` kept for a red seed, a check without the network or GitHub down; the bench stays here. The bullets below it are marked as from before 2026-12-09.
- `HANDOFF.md`: the T14 line now says the full CI runs on GitHub.
- The due line (`tools/ci_due.py`) and the guard's full-CI timer say to record the green GitHub run (`tools/ci_gh.py --record`), or start one, rather than run it on the T14 or the Omen. The away-work skill says the same; `tools/land.sh`'s comment and `ci_due.py`'s docstring no longer say the forge has no CI.
- Tests: `tools/test_ci_due.py` (43) and the guard's 39 pass with the new words. The guard is 0.9.1.
Mods row: n1209l-da-guard-ci-timer-github
- Not seen in a client: docs and tool messages.

## Decisions pending (for the owner)

- None.
