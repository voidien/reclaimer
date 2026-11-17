## 2026-11-17: the full CI on `8918a4669` is green (the record, and the count set back)
The full set (`tools/ci-local.sh`, a clean checkout with real saves) ran on the Omen straight after drone takeover PR 2b (`8918a4669`, flying one of your helper drones), which changes how a drone's body is saved in the link, the outbox and its wreck, and adds the restart pair `aFlownDroneOutlivesACrash`; the T14's docked-here merged just before it. **Green in 1233 s**, its 47 restart tests in two lanes in 812 s.

- `HANDOFF.md` and `docs/testing.md` ("CI") name the run, and the merge count is set back to the game-code merges since `8918a4669`: 3 (burn-test, formation and held-62-frigate).
Not seen in a client: docs only, nothing in the game changes.
