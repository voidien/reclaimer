## Debug tools: `debug orbit catchup <seconds>`, the orbit catch-up's dry run (2026-11-29)
- **What changed:** a read-only debug aid (decided alone, the trial's rule and the standing yes for read-only debug commands; row `n1129k-da-debug-catchup`). `debug orbit catchup <seconds>` says what the orbit catch-up would do to each loaded vessel in the reach of the real black hole nearest the caller, were it away that long, from its state now (`OrbitReadout.catchUp`):
  - how its path ends (`OrbitPath.walk`): ON, LOST at the edge, LEFT the reach, or CLIPPED at the level's height;
  - after how long, where, and how far from where it is;
  - its seconds in the inner band;
  - the tears the band would owe, and the blocks it would tear (`TideReplay`, counted with nothing broken; the hull's blocks at their offsets, costed as the live tides cost them).
  
  Nothing is moved or broken. It lets the catch-up's maths be checked in a game before the wake that moves vessels is built. `docs/debug-commands.md` says so.
- **Tests:** GameTest `CatchUpReadoutGameTests.aDeckAtRestNearABlackHoleWouldBeLostIfAwayAMinuteAndNotIfASecond` (main, batch `catchup_readout`): a deck at rest 5 r from the black hole nearest spawn reads LOST away a minute (a free fall from 5 r takes about 6 s round a medium one) and ON away a second, and the dry run does not move it. `DebugCommandsListedTest` finds it listed. RESULTS_LINE
- **Fault checks (`tools/fault.py`):** FAULTS_LINE

## Decisions pending (for the owner)
- None.
