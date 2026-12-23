## 2026-12-22: Tools, a client look started through a script takes both heavy slots (`heavy-reads-scripts`)

- **What changed:** `tools/heavy.sh` knows a client look or a restart test by its name in the command or in a batch's steps, and gives it both slots. A step like `bash look3.sh` hid that name, so the look ran as a one-slot job: one met another worktree's client, took no picture and lost over an hour's wait. It now reads the scripts of one's own that a command or a step runs, one level deep and without their comment lines, and knows `look_lib.sh`, which every look script loads. A script under a `tools/` folder is still known by its name alone, since `verify.sh` names restart tests it does not run.
- **`tools/heavy.sh --queue`** marks a waiting batch with ", in both slots" too; before, it said so only of a job named on the command line.
- **Tests:** `tools/test_heavy.sh`, 5 new checks. 5 of 5 faults in `heavy.sh`, each by the check meant for it (a script that starts the client not known; the folder a step went to forgotten; a comment read as a command; a script in `tools/` read; a waiting batch not read by `--queue`). Two ran with the whole of `test_heavy.sh`, and all five with its new block alone, on copies of `tools/`.
- **Left:** a script that starts another script which starts a look is not seen; `VR_HEAVY_WHOLE=1` says it for any job.

## Decisions pending (for the owner)
- (n1222z-da-heavy-reads-scripts) A look started through a script takes both slots, decided alone (a tool).
