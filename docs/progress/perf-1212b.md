## Performance: the 12-12b pass, measured (2026-12-12, perf-1212b)

- Server: `tools/bench.sh` on main 21824d7f3, the first run since 12-09: every case at or under its baseline, none marked "look" (all 2.02 ms a tick against 2.09, rocks 1.25 against 1.39, parked 1.18 against 1.17, held 0.134 against 0.154). The parked case's worst whole tick is 2.96 ms, against 8.1 before `held-stagger-safety`: its known issue (`measure-tick-costs`) is brought up to date and that fix sketch taken off it.
- Client, drawn on the 3080 (`VR_GPU=1`; `docs/machine.md`): a full `perf-sweep.sh` on main 12587dac0 holds 60 frames a second in every scene with 1.2 to 2.9 ms of drawing; against 12-10's sweep the dear scenes are cheaper (`perf_holo` 37% less of our time, `perf_parked` 47%, `perf_all` 52%, the meshes kept on the card since then). Every HUD layer together went from 47 to 98 µs a frame (the UI redo's cluster layers), about 0.3% of a frame: left as it is.
- The first sweep of the pass ran on Xvfb's llvmpipe (the test client draws on the CPU without `VR_GPU=1`) and read every path about 5 times dearer than 12-10's, the hologram draw (`render/holo/HoloGpuDraws`) 8.9 ms a frame; a fix that sorts a hologram's quads again only once its view turns 2 degrees was built for it, then measured on the card (3 sweeps a side): 650 µs with it, 575 without, no gain, and taken out (reverted in this branch). The sweep now records its renderer and warns of one on the CPU (`perf-sweep-renderer`).
- Found and fixed apart: body parts on the card re-sent every uniform for each part (`body-gpu-uniforms`, 354 to 227 µs a frame in `perf_parked`).
- Known issues filed with this note: `mp-sable-carried-pullback` (rewritten from `ship-leave-grace`'s run's events: a player moving at a vessel's speed with neither Sable tracking it nor the hold holding it was pulled back by the mod's speed check and vanilla's) and `mark-labels-top-edge` (look-batch-1212b's sighting of labels piled at the screen's top).
- Not seen in a client: docs only; the sweeps' shots are in `~/Projects/reclaimer-audit/solo-1212b/sweeps/`.
- Ref: `perf-1212b`.

## Decisions pending (for the owner)
- None.
