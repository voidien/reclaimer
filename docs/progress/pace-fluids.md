## 2026-12-21: The pace estimator prices our fluids' buckets, and dust brought by drones (`pace-fluids`)
- `tools/pace.py` priced a fluid in mB already but stopped at its bucket ("no recipe makes purified_water_bucket", playthrough item 100). A Spout now fills each of our fluids' buckets in it, from the fluids the recipes name.
- `--drones N` adds a line: how long N helper drones take to bring all the dust, at the 3.5 a minute each measured on 2026-12-21, while the player does other things. The whole Climate Shield (4 pylons, 10,284 stones, 256 cells) is 75,056 dust: 44.7 h for 8 drones.
- Tests: `tools/test_pace.py`. Faults: 3 of 3 caught (no bucket step; every fluid's bucket, ours or not; the drones' count left out).
- Not seen in a client: a tool.
