# ci-stale-compile (2026-12-11, solo 12-11b)

Docs: GitHub's red run 48854513788 on a869356d8 recorded as a known issue (`docs/known-issues/ci-restart-stale-compile.md`). One restart job failed to compile `BodyData` while every other job compiled the same commit; the next run, 48856423690 on 0cfd9962d, was green on all 78 jobs, that one included. Cause not found; to watch.

## Decisions pending (for the owner)
- None.
