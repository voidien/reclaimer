## Debug: debug experiment runs a named hypothesis from a snapshot (2026-12-09, experiment)

- The last of the physics tools from the owner's ideas file (plan n1207a-physics-tools, `experiment`): `debug experiment <name>` reads `void_reclaimer/experiments/<name>.json` in the world's folder (`debug/Experiment`, pure): the snapshot to start from, ticks to watch, a sample interval, pushes (a vessel by name, a speed and a spin) and expectations (a vessel's or player's distance moved, end speed or top speed within a range). `debug/ExperimentRun` restores the snapshot, pushes 3 ticks later, watches every vessel in the cube and every saved player tick by tick, and `debug/ExperimentRecord` (pure) reports each one's numbers and samples and each expectation's verdict, to chat and to `<name>.result.txt`. Dev runs only, as snapshots.
- Tests: `ExperimentTest` (3 unit: a file read with its defaults, a wrong file's words, a known run's numbers and verdicts); `WorldSnapshotGameTests.aKnownExperimentGivesItsKnownNumbers`: a vessel pushed at 2 b/s up for 40 ticks moves 3 to 5 blocks ("holds"), a top of 50 to 60 "fails", the result file holds the report.
- Docs: `docs/debug-commands.md` (a task row and the command row); the physics-tools line leaves `docs/debug-tools-backlog.md`, all of it built.
- Not seen in a client: a debug command's lines.
- Seen to fail (`tools/fault.py`): 9 of 10 faults caught (no push, a one-tick watch, the result file short, moved read as speed, a range's top bound, a range given backwards, no samples; two more in a second run). The one not caught: pushes given at once instead of 3 ticks after the restore still took, since a restore already gives a kept vessel its speeds 2 ticks after its teleport; the 3 ticks stay as a margin for a vessel put back new.
- Known issues: none.

## Decisions pending
- n1209m-da-experiment-file: experiments are JSON files the developer writes in the world's folder (no command writes one), measured as distance moved, end speed and top speed; a player's speed is the server's, from its last two places.
