## Docs: ci-record-1218e, the full CI's green run on 9cf91bf56 recorded (2026-12-18, ci-record-1218e)

- `python3 tools/ci_gh.py --record --run 50383764717`: the GitHub Actions run on 9cf91bf56 (real-reload, which changed a restart test file, `RestartTests.java`, so a run was due) was green in 1363 s, seed 2633571317. Since the last record: green on 3ad83f8ba (run 50379952048); red on 1874ddc6c (run 50375154088, seed 410312134: the two `cc_real_turtle` tests did not write `out.txt` in 800 ticks), a flake whose root cause a lane of its own (fix-real-turtle-red) is finding.

Tests: none (docs only).
Not seen in a client: docs only.
Left: nothing.

## Decisions pending (for the owner)
- None.
