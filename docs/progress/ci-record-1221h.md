## CI: ci-record-1221h, the full CI record on 8df84ad8c (2026-12-21, ci-record-1221h)

- Records GitHub Actions' green run on 8df84ad8c: 1280 s, batch order seed 2381859544, run 50954699069 (`python3 tools/ci_gh.py --record`).
- The next run, on 0b742a85e (run 50955062605), was red on the count in `docs/known-issues.md` alone, and stopped before its main GameTests: `land-issue-list` has the cause and the fix. The code since 8df84ad8c passed `tools/verify.sh all` on this machine in batches, not yet a full CI.
- Tests: the full CI run itself.
- Not seen in a client: nothing to see (a record).
- Known issues: none.
