## ci-reset-cf982c205: the full CI is green on cf982c205, run alone with memory sampled (2026-11-28)

- The owner asked for one full CI on the Omen with nothing else running and a sampler on, before the first away-work night. Green in 1,195 s, seed 460456605.
- **Memory (sampled every 10 s, 119 samples):** the least memory available was 12.3 GB of 31, while the two main-suite lanes ran side by side (about 7.0 GB each); the Aeronautics suite alone reached 11.2 GB, with more free than that. Swap did not move (3.0 GB was in use before the run, left from the two-lane measurement, and 3.0 GB after). Something waited for a CPU at most 11% of a ten-second window, for memory 0.2%, for the disk 5%.
- So a full CI alone leaves about twice the 6 GB the owner set as the line. What would bring a night under it is anything heavy beside it: the two-lane verify measurement ran three servers at once and left 2.6 GB.
- `tools/ci_reset.py --seed` wrote the run into `HANDOFF.md` and the record. Docs only. The samples are kept outside the repository (`reclaimer-audit/ci-samples-cf982c205.txt`).

Known issues: none.
