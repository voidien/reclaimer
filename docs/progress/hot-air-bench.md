## HotAirBench: how hard a full burner lifts at each `hotAirStrength` (i040, 2026-11-13)
The owner's audit answer to i040 was to lower the burner in the pack's config, not in code, and to have the T14 measure the number. `gametest/HotAirBench` (`tools/gametest.sh aero anAirshipClimbBench`, only when named) does it; the numbers below are its.

- **The bench.** For each of `hotAirStrength` 0.9, 1.0, 1.1 ... 1.5 it builds a fresh showcase `earth_airship` (weight 119.75, a balloon of 246 m³ with the burner lever on), lets the balloon fill for 600 ticks with the strength at 0 so the ship rests on its cradle, sets the value and watches 200 ticks, logging a `BENCH hotair <strength>:` line: the rise between ticks 40 and 200, the mean blocks a second, the speed at the end, the height each second and the balloon's own lift, hot air and capacity. It only sets the strength in the running server's config and puts it back, even when a step fails (each step is `guarded`).
- **Two things found on the way.** A ship put back on its cradle and reused remembered the last run (the same value climbed at half or double the rate), and a descending order of values broke the balloon: so each value gets a fresh ship. An Earth level with no player and no forced chunk lets Sable go of a ship after about 95 ticks, so the bench forces the 5 by 5 chunks round the site while it runs.
- **Numbers** (showcase airship, full burner, one fresh ship per row):

| `hotAirStrength` | balloon lift | mean climb, ticks 40 to 200 | speed at tick 200 |
|---|---|---|---|
| 0.9 | 221 | does not rise | 0 |
| 1.0 | 246 | 0.14 blocks/s (it rises 1.6 blocks and stops) | 0.04 |
| 1.1 | 271 | 1.6 blocks/s | 1.25 |
| 1.2 | 295 | 3.1 blocks/s | 2.4 |
| 1.3 | 320 | 4.5 blocks/s | 3.5 |
| 1.4 | 344 | 5.9 blocks/s | 4.5 |
| 1.5 (Aeronautics' default) | 369 | 7.4 blocks/s | 5.5 |

  Break-even is `hotAirStrength` 1.0 on this ship (a balloon of 246 m³ at 119.75 weight). Above it the climb grows about 1.4 blocks a second for every 0.1; the speed at the end is below the mean, so drag is bending the climb over.
- **Proposal (taken alone, the owner's to change): `hotAirStrength = 1.2`.** A full burner then lifts the showcase ship about 3 blocks a second: a gentle climb that is still a climb. It keeps a margin of 20% over break-even for a ship that carries more weight for its balloon than the showcase does; 1.1 (1.6 blocks/s) is gentler still but leaves 10%. Lift scales with the balloon's volume against the ship's weight, so a small balloon on a heavy hull will not rise at 1.2 and a big one on a light hull will still climb fast: the number is for the showcase's ratio, and the player trims the burner signal for the rest.
- **Not shipped here.** The value goes in `README.md` "Recommended settings" and `docs/pack/defaultconfigs/aeronautics-server.toml` (`[physics]` `hotAirStrength`, Aeronautics 1.3.2's `aeronautics-server.toml`) in the Omen's PR: the README's burner line says a number will follow (`PROGRESS.md`, "The README's burner line"). The `(i040)` line in `docs/approved-ideas.md` is struck by the Omen once that lands.
- Docs: the `anAirshipClimbBench` row in `docs/debug-commands.md`.
