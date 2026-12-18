## framecost-ab: one file's before and after in the running test client, `tools/client-test/ab.sh FILE REF N` (2026-12-18)

- Builds the approved backlog item n1202a-framecost-ab-swap (its line leaves `docs/debug-tools-backlog.md`). Most of it was already in `tools/client-test/ab_swap.py` (n1202b-framecost-ab-swap-script, 2026-12-10), which A/Bs every changed file through a perf scene; this adds what n1202a asked for beside it rather than a second copy of the swap and restore logic:
  - `tools/client-test/ab.sh FILE REF N [PATTERN] [FRAMES]` (new): one file, measured where the player stands. It is `ab_swap.py here PATTERN --file FILE --base REF --rounds N --frames FRAMES`, PATTERN defaulting to FILE's class name (which names its own framecost rows).
  - `ab_swap.py`: SCENE `here` measures with `quick.sh framecost F` (300) after 2 s to settle (`VR_AB_SETTLE`) and the jitter, each side's table kept as `build/ab/<round>-<side>.txt`; `--file PATH` (repeatable) swaps only the named files, refusing one this checkout did not change from REF; `--frames F`; the table's heading (the whole frame, the game's drawing, ours) is taken every round beside PATTERN's rows; after the medians, a "means and spread:" block gives each row's mean ± sample standard deviation a side, the change in µs and per cent, and Welch's t against the two-sided 95% Student bound for its degrees of freedom ("clear", "within the noise", "too few rounds", "no change"). The restore was already a `finally` (Ctrl-C, SIGTERM, SIGHUP); `ab.sh` `exec`s it, so a signal reaches it straight.
  - `tools/verify.sh` runs `tools/test_ab_swap.py` when `ab.sh` changes too; `tools/light.sh` lists `test_ab_swap.py` as light (temp git repo and stand-ins only).
- Listed in `docs/debug-commands.md` (a row for `ab.sh`, and the `ab_swap.py` row widened).

Tests: `tools/test_ab_swap.py`, 5 new cases beside the 5 old: here mode with one named file (only that file swapped, the other changed file untouched, the frames passed, the heading rows and the means block), a named file that did not change refused, Ctrl-C mid-run puts the file back and swaps it in again, `compare` on holo-normal-once's hand-taken rounds of 2026-12-02 (mean 3204.25 ± 20.66 against 2824.75 ± 11.64, t -32.0, clear) and on overlapping and too-few rounds, and the heading read in µs. Seen to fail: `tools/fault.py`, 8 of 8 tool faults caught (`~/Projects/reclaimer-audit/solo-1218/framecost-ab/faults.txt`): the mean taken as the median, the spread as the population deviation, the bound fixed at 1.96 whatever the degrees of freedom, the restore skipped, `--file` ignored, the heading not taken, the whole frame's milliseconds read as microseconds, the sides not alternating.

Not seen in a client: tool only, nothing a player sees. The real try (2026-12-18, the headless test client in `vrtest` where it loads, deep space, frame limit 120): no recent perf change could be swapped (holo-normal-once, perf-1212b and the framecost probes each add or change a method since, which `swap` refuses), so the REF was a throwaway commit, `007ed4c62` (not on any branch), whose `SpaceSpecksRenderer` walks two more cells a side (cells past the radius are culled, so it draws the same). `tools/client-test/ab.sh src/main/java/com/voidreclaimer/client/render/SpaceSpecksRenderer.java 007ed4c62... 2 SpaceSpecks 300` took 45 s, put the file back (git status clean) and printed, after its rounds and medians:

```
means and spread:
  (the whole frame): old 8410.0 ± 0.0 µs, new 8415.0 ± 7.1 µs (2 and 2 rounds); new - old +5.0 µs (+0.1%), t +1.00: within the noise
  (the game's drawing): old 4675.0 ± 106.1 µs, new 4865.0 ± 148.5 µs (2 and 2 rounds); new - old +190.0 µs (+4.1%), t +1.47: within the noise
  (ours): old 693.8 ± 6.5 µs, new 668.1 ± 13.2 µs (2 and 2 rounds); new - old -25.7 µs (-3.7%), t -2.48: within the noise
  render/SpaceSpecksRenderer stage: old 156.7 ± 2.3 µs, new 129.2 ± 4.0 µs (2 and 2 rounds); new - old -27.5 µs (-17.6%), t -8.35: within the noise
```

The specks row is 27.5 µs (18%) less in every round, but with two rounds a side Welch's t has about 1.6 degrees of freedom and a bound of 12.71, so it says "within the noise": N of 4 or more is what makes a verdict (holo-normal-once's four rounds a side give t -32, clear). The whole frame holds the 120 limit's 8.41 ms on both sides.

Left: nothing for this item. `ab_swap.py`'s scene mode and `ab.sh` share the code; `tools/perf-ab.sh` (the bench's ABBA) stays a third, separate tool.

## Decisions pending (for the owner)
- (n1218h-da-ab-shape) The item built as `ab_swap.py`'s `here` mode plus a thin `tools/client-test/ab.sh`, not a separate script: ab_swap.py already had the swap, the alternation, the jitter and the restore, and two copies would drift.
- (n1218h-da-ab-args) `ab.sh FILE REF N [PATTERN] [FRAMES]`: the backlog's three arguments first, as written there; PATTERN defaults to FILE's class name (its rows carry it), FRAMES to the game's 300.
- (n1218h-da-ab-settle) 2 s settle after each swap before measuring, then ab_swap's random 0 to 5 s jitter (`VR_AB_SETTLE` changes it): a swap stalls a few frames, and the jitter already kept periodic costs from falling on one side.
- (n1218h-da-ab-stats) Mean ± sample standard deviation a side and Welch's t against the two-sided 95% bound for its degrees of freedom (a df between table rows takes the smaller df's, the safe side): with N of 2 to 4 rounds a fixed |t| > 2 would call noise clear. The medians block stays above it as before.
- (n1218h-da-ab-heading) The whole frame, the game's drawing and ours are taken every round whatever PATTERN says, as rows named `(the whole frame)`, `(the game's drawing)` and `(ours)` in µs: every perf note gives the whole frame beside its own row.
