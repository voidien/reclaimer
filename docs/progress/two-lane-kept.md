## Docs: two-lane verify measured again and kept at one lane (2026-11-30)
- **What changed:** after the 11-29 verify slowdown was found and fixed (portal-scan, 61f91210e; audit row n1201a-t-verify-slow asked to then "measure two lanes again and bring me the numbers"), six runs each way on main cc64fdf94 measured verify's GameTest part:
  - one lane (main beside Aeronautics): a mean of 273 s;
  - two lanes beside Aeronautics: a mean of 200 s, 73 s (27%) less;
  - memory was not sampled.
- **The owner's answer (2026-11-30):** keep one lane.
- **Where it went:** `docs/testing.md`'s two-lane bullet now holds the numbers and the answer. `HANDOFF.md` drops its later idea "two-lane verify with memory caps".
- **Tests:** docs only. `HANDOFF.md` is in `tools/rule-files.txt`, so this branch runs fastTest.

## Decisions pending (for the owner)
- None.
