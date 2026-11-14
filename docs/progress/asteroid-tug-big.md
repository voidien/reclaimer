## 2026-11-13: Asteroid tug, PR 5: a bench tows bigger rocks (`AsteroidTugBench`)
The owner's answers on the tug (2026-11-02): "up to about 500 blocks, then test bigger". This measures it; the limit stays 500 until the owner chooses (a balance call).

- **`bigRockTowBench`** (`gametest/AsteroidTugBench`, run only when named: `tools/gametest.sh main bigRockTowBench`): a tug on a ship of 28 blocks (27 iron and the tug) grabs a cube of metallic rock of 512, 1,000, 2,197, 4,096 and 8,000 blocks (`asteroids.tugMostBlocks` raised for the run), waits 5 ticks for the joint, then sets the two drifting at 2 blocks a second for 220 ticks. Each size is a `TUGBENCH` line. In `docs/debug-commands.md`.
- **Measured on the Omen (2026-11-13):**

  | Rock | Grab (fill + make it a ship) | Tick while towing, mean / max | Sable physics, mean / max | Went | Slipped on the ship |
  |---|---|---|---|---|---|
  | 512 | 44.6 ms | 0.88 / 3.69 ms | 0.19 / 1.37 ms | 22.00 blocks | 0.000 |
  | 1,000 | 33.2 ms | 0.70 / 2.97 ms | 0.20 / 2.42 ms | 22.00 | 0.000 |
  | 2,197 | 66.9 ms | 0.66 / 4.22 ms | 0.24 / 3.66 ms | 22.00 | 0.000 |
  | 4,096 | 104.6 ms | 0.46 / 1.64 ms | 0.16 / 1.27 ms | 22.00 | 0.000 |
  | 8,000 | 122.9 ms | 0.52 / 6.14 ms | 0.21 / 5.61 ms | 22.00 | 0.000 |

  The joint held every rock, a ship of 28 blocks against a rock 285 times its block count. Towing costs nothing measurable at any size; the grab is one hitch of up to about an eighth of a second (making the rock a ship), once.
- **Found:** a ship given a speed in the same tick a Sable joint is made to it does not move at all; five ticks later it does (the first run measured 0.00 blocks for every size). Tug PR 4's test found the same.
- **The full CI's counter** (`HANDOFF.md`): CI #8 ran green on 2ac78f7d (886 s, 32 restart tests in 2 lanes), after CI #7 on fadcc173 (880 s); neither had been written in, so the line said 424949e0 and the count had run to 14. Now it names 2ac78f7d, counting the two code merges since (080f9e5c, d2a5a9f5). d2a5a9f5's "saved data" flag was the method name `fieldOf`, not a codec field.
- Docs: `docs/design/plans.md` (the tug: bigger rocks measured).

## Decisions pending (for the owner)
- **The tug's limit stays 500 blocks.** Default kept; the numbers above say 8,000 is cheap. Row `n1113z-tug-cap` on the Running page.
