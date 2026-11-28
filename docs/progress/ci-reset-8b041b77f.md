## ci-reset-8b041b77f: the full CI is green on 8b041b77f, the first run in a shuffled order (2026-11-27)

- The full CI ran on `main` at 8b041b77f on the Omen, straight after `far-screens-multi-place`: green in 1,197 s, with the main suite in the batch order of seed 574626712 in both lanes (925 and 924 tests) and all 58 restart tests. The script was `ci-shuffled-order`'s, run before it merged, to see it whole once.
- `tools/ci_reset.py --seed 574626712` wrote the run into `HANDOFF.md` and `docs/testing.md`'s record; the count of game-code merges is 0.
- Docs only.

Known issues: none.
