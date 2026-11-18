## 2026-11-17: the full CI on `83daaee30` is green (the record, and the count set back)
The full set (`tools/ci-local.sh`, a clean checkout with real saves) ran on the Omen, owed since drone-hop (`54f88523c`) changed a restart test. It ran on `83daaee30`, drone takeover PR 4a (`drone-rows-look`), the last of the plan. **Green in 1257 s**, its 48 restart tests in two lanes in 830 s.

- `HANDOFF.md` and `docs/testing.md` ("CI") name the run, and the merge count is set to 1: the game-code merges since `83daaee30`.
- `HANDOFF.md`'s first "Where things stand" item: far machine screens and drone takeover are built; what is left of step 6 is the Fabricator's far screen and the Monolith's.
Not seen in a client: docs only, nothing in the game changes.
