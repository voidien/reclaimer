## Tools: ab-few-rounds, an A/B run says before it starts when its rounds are too few for a verdict (2026-12-18, ab-few-rounds)

- framecost-ab's own try (two rounds a side) showed a row 18% lower in every round still read "within the noise": with two rounds a side Welch's t has about 1.6 degrees of freedom and a bound of 12.71. `tools/client-test/ab_swap.py` (and `ab.sh` through it) now says so before the first swap when `--rounds` is under 4 a side (`FEWEST_FOR_A_VERDICT`), and its default is 4 rounds (it was 3). Nothing else changed.
- Docs: `docs/debug-commands.md` (the `ab_swap.py` row).
- Tests: `test_ab_swap.py`'s `test_too_few_rounds_for_a_verdict_are_said_before_the_run` (3 rounds warned, 4 not); seen to fail (faults 2 of 2).
- Not seen in a client: tool only.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-ab-few-rounds) Under 4 rounds a side an A/B run warns that no verdict can come, and 4 is its default (it was 3): a run is about a third longer, but a 2- or 3-round run could not tell a clear change from noise. Tool default, decided alone.
