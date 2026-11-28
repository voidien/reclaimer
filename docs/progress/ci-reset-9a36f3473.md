## ci-reset-9a36f3473: the full CI is green on 9a36f3473, the first run of the merged shuffle script (2026-11-28)

- The owner asked for one full CI on current main, as the first run of the merged script and the first to write into the run log. Green in 1,194 s on the Omen, seed 464801765. Checked: the seed is on the output's second line and in both lanes' logs; `build/ci-last.txt` reads "green on 9a36f3473 in 1194 s, from 2026-11-28 10:19, batch order seed 464801765"; the run log holds 52 lines of this run, the seed on `gametests-lane1`, `gametests-lane2` and `all` and on no other step.
- `tools/ci_reset.py --seed` wrote the run into `HANDOFF.md` and the record.
- Docs only.

Known issues: none.
