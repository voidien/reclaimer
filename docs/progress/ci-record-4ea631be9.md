## 2026-11-17: the full CIs on `84ed4e072` and `4ea631be9` are green (the record, and the count set back)
The full set (`tools/ci-local.sh`, a clean checkout with real saves) ran twice on the Omen during the 11-17 stretch, each straight after a merge that changes saved data. **`84ed4e072`**, after drone takeover PR 1 (a player's helper drones on the shell list): **green in 1191 s**, its 45 restart tests in two lanes in 786 s. **`4ea631be9`**, after drone takeover PR 2a (`fc8c00d2b`: a drone's link number and its tag in the link and the outbox, and a new restart pair), with the T14's scene-dock merged just before it: **green in 1234 s**, its 46 restart tests in two lanes in 810 s. One record for both, so the first was not recorded only to be passed at once.

- `HANDOFF.md` and `docs/testing.md` ("CI") name the runs, and the merge count is set back to the game-code merges since `4ea631be9`: 0.
Not seen in a client: docs only, nothing in the game changes.
