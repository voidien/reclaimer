## 2026-11-18: a hop refused for a wake says so
A known issue from the hop's part 1 (2026-11-16, `docs/known-issues.md`): a hop asked while a wake was already on its way was refused as `WAITING`, "a link is on its way already", which is wrong when the wake is a Leave Shell, a lost signal or a lost body.

- `Links.Result.WAKING` (new), "a wake is on its way already": `Links.hop` now gives it when a wake for the player is queued. `WAITING` is left for a link that waits on its shell's chunks (`ShellReach`).
- GameTest `LinkHopGameTests.aHopWaitsForAWakeAlreadyAsked` now asks for `WAKING`.
- Lang: `link.void_reclaimer.result.waking` (runData).
- `docs/known-issues.md`: its line is gone.

Not seen in a client: one chat line, in the same form as the other refusals beside it.
