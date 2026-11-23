## `tools/fault.py` runs the test once with no fault first (2026-11-23, `fault-baseline`)
Built from the owner's answer of 2026-11-23 on the Running page: idea `t1122b-fault-baseline`, "Build it (recommended)".

`tools/fault.py` read any failing run as "caught", so a test that was red to begin with "caught" every fault, and each fault script of a GameTest had to run the baseline by hand first (the `fault-bt.sh` pattern; on 2026-11-17 a `scene dock` run "caught" three faults with a test that never passed).

- **The baseline.** Before the first fault, each distinct test of the command line (`main`, `aero`, `restart`, `unit` or `tool`) runs once with no fault in, by the same command and the same reading as a fault run. Green says "Baseline green: <test>" and the faults go on. Red, a run that does not compile, a run that ran no test, a run that ran out of time and a tool test that proves nothing (no test, a script that is not there) stop the whole command with exit 3 ("it proved nothing"), print the failures (the first six) and say "The test fails before any fault ... a fault would be 'caught' by a test that was already red, so none was run"; no file was touched. Three faults on one test run it once, not three times. It costs one more run of each test: about 1.5 minutes for a GameTest, half a minute for a unit class, a second for a tool.
- **`--no-baseline`** as a first argument skips it, for a script that has just run the test itself (`--warm` and `--no-baseline` come in either order). The fault scripts I have kept in the scratch folder still run their own baseline first, so they pass it.
- **Docs.** The `tools/fault.py` row of `docs/debug-commands.md` says it; the exit 3 line of the tool's own help says "or the test was red before any fault".
- **Tests.** `tools/test_fault.py` (which `verify.sh` runs) gains the flag reading (either order, none), the one-run-per-test list, `baseline` over a green GameTest, a red one, one that does not compile, one that timed out, one with no test summary, a green restart test, and four real tool runs (a green script, a red one, one that runs no test, a script that is not there); and the whole command run as a process: a red tool test stops it with 3, "fails before any fault" on stderr, and the faulted file is untouched.

Seen to fail (`tools/fault.py --no-baseline "tool python3 tools/test_fault.py"`, 2026-11-23; the flag is the point: the tool's own baseline was green first): 5 of 5 caught.
- The baseline switched off in the command (`if False:`): the whole-command test fails (a red tool test went on to the faults) and 3 more.
- Every fault's test listed, not each test once: the one-run-per-test check fails.
- A run with no test summary counted green (`passed or not failures`): "a run with no test" fails.
- A red tool test counted green (`verdict != "nothing"`): "a red tool test" fails.
- `--no-baseline` not read as a flag (the loop reads only `--warm`): the flag test fails.

Not run on a real GameTest in this PR: the reading of a GameTest run is the one the faults already use (`read`), and the unit tests drive it with GameTest, compile-error, timeout and no-summary output; the first real use is the next fault run after the merge.

Client look: not applicable, a tool with no player text.

- Closes: t1122b-fault-baseline

## Decisions pending (for the owner)
- `t1123a-fault-baseline-choices` (default taken: **on by default, with `--no-baseline` to skip it; a red baseline exits 3, "proved nothing"**). The idea said a baseline run "that stops with 'the test fails before any fault'". Off by default would leave the trap it is meant to close; the cost is one more run of each test in a fault script that already ran the baseline by hand. A separate exit code for "red baseline" (4) would tell it from "did not compile" (3), at the price of one more status for every script that reads them; not done.
