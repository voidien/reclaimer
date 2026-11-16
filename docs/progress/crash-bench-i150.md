## The crash bench before and after i150 (2026-11-16)

`ShipCrashGameTests.shipCrashYawBench` (`tools/gametest.sh main shipCrashYawBench`, about 20 s) was run on `722ba77ae` (main just before i150) and on `5d33c814c` (i150 merged), on the Omen, back to back. Glass broken of the 13 in the wall, at 8 / 15 / 22 / 30 blocks a second:

| Yaw | Spin | Before i150 | After i150 |
|---|---|---|---|
| 0 | still | 9 / 9 / 9 / 9 | 9 / 9 / 9 / 9 |
| 0 | 90°/s | 5 / 7 / 10 / 9 | 2 / 6 / 5 / 7 |
| 10 | still | 4 / 7 / 8 / 9 | 2 / 3 / 4 / 8 |
| 10 | 90°/s | 2 / 5 / 5 / 6 | 1 / 1 / 2 / 2 |
| 30 | still | 1 / 1 / 3 / 2 | 1 / 1 / 2 / 1 |
| 30 | 90°/s | 1 / 2 / 2 / 2 | 1 / 1 / 1 / 1 |
| 45 | still | 3 / 3 / 3 / 3 | 1 / 1 / 1 / 1 |
| 45 | 90°/s | 1 / 1 / 3 / 3 | 1 / 1 / 1 / 1 |

147 glass in all before, 96 after. The deck all but stops in every case, before and after: it keeps 2 b/s or less along the wall's normal, once 2.5 before and once 4.2 after (turned 10 degrees at 30). The "before" column matches the i152 table of 2026-11-12 cell for cell.

- **What it means:** a head-on crash is unchanged. An angled or spinning one now breaks only what the hull's leading corner or edge touches; the rest of the edge, which the dead stop leaves short of the wall, used to count by the quarter rule alone and now breaks nothing. That is what the touch test does by design (the i150 review's refuted finding said the same of the row behind), but it goes the other way from the 2026-11-12 note that a corner-first crash already breaks too little ("if a fast crash should plough deeper, the bench is now there to tune it against").
- Nothing changed in the code.

## Decisions pending (for the owner)
- **`n1116s-crash-touch-angled`: i150 also cut what an angled crash breaks.** Default taken: keep i150 as merged, since it is the approved touch test and the dead stop is the owner's "real stop only". If a fast angled crash should plough deeper, that is a change of its own (a crash that does not stop dead at weak blocks), tuned against this bench; taking i150 back out is the other choice.
