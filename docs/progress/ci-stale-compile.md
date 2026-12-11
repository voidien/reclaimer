## Docs: CI's one stale compile recorded as a known issue (2026-12-11, ci-stale-compile)

- Docs: GitHub's red run 48854513788 on a869356d8 recorded as a known issue (`docs/known-issues/ci-restart-stale-compile.md`, status narrowing), and `docs/known-issues.md` rebuilt. One restart job failed to compile `BodyData` while every other job compiled the same commit.
- Tests: none needed (docs only); the next run, 48856423690 on 0cfd9962d, was green on all 78 jobs, that one included.
- Known issues: the cause is not found; to watch on the next red restart job.
- Ref: `ci-stale-compile`, run 48854513788.

## Decisions pending (for the owner)
- None.
