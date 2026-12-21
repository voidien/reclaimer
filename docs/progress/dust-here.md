## 2026-12-21: `debug density` reads the dust density where you stand (`dust-here`)
- The machine-rate pass of 2026-12-21 (playthrough log items 113 to 118) had no chat readout of a cloud's density: only photo mode's G panel showed it, so the pass worked it out from a 5-minute `debug pace` lap. Built under the standing yes for read-only debug commands, once the stretch's approved work was done.
- `debug/DensityReadout`: `/void_reclaimer debug density` prints the cloud's kind and its density where the command runs, then the dust a minute that gives holding still, flying at 10 b/s, and a collecting helper drone on that spot, with how long the drone takes to fill its tank; from the config's `dust.trickle`, `dust.scoop`, `helper.collectRate` and `helper.tank`, through `DustTicker.gainPerTick` as the ticker and `HelperDrone.gather` count it. Outside every cloud it says so. It changes nothing.
- `docs/debug-commands.md`: the command's row and a task row.
- Tests: unit `DensityReadoutTest` (3: the rates at density 0.65, a drone's share and tank from the config, outside every cloud). Faults (`tools/fault.py`, light lane): the drone's share ignored, the flying speed not turned into blocks a tick, the tank time inverted, the outside-a-cloud line skipped: 4 of 4 caught. No GameTest of its own: the density it prints is `DustField.sample`, which `DebugReadoutGameTests` already reads.
- Not seen in a client: the readout's lines, to run in a cloud in a later client look (the pass measured 3.91 a minute still at about density 0.65, which the readout should match).

## Decisions pending (for the owner)
- (n1221a-da-debug-density) Decided alone (a debug tool): `debug density` reads the density and the rates it gives, in plain words like `debug pace`; yours to undo on the Running page.
