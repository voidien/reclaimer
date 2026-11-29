## fault-chain-again: a fault missed in a chain runs again at once, and its first run's output is kept (2026-11-29)
Tools only; known issue L211 narrowed. Twice a fault in a chain of `tools/fault.py` faults came out wrong (passed as if the code were good on 2026-11-14, "proved nothing" on 2026-11-28) and was caught when run alone; the cause was never found, partly because the chain's output had been cut to its summary lines. The rule until then was a person's: run such a fault again alone.

- **`fault.chained` (new).** In a chain, a fault that is not caught or proves nothing is run again at once, and the second run is its verdict; the first run's whole output is written to `build/fault-chain-N.log` (N its number in the chain), dropped when it was caught, and a line says when the two runs differ, naming the log to keep. A real miss stays a miss: it is just run twice. A single fault runs once, as before.
- `one`, `one_tool` and `one_datagen` take an optional file to write a run's whole output to (`keep_output`); `one` also takes a stand-in for `run_faulted`, for a test.
- **Found and fixed on the way: fault.py's own test could not be fault-checked.** `tools/test_fault.py` calls fault.py's functions in its own process, they print what they found, a SyntaxError the test provokes on purpose among it, and a tool's run is read by the last exception it names: so `"tool python3 tools/test_fault.py"` as a fault's test always proved nothing, its baseline too (on main as well). The test now keeps what they print and shows it only when an assertion fails, ahead of its traceback, so a green run reads as passed and a red one as caught.
- Tests in `tools/test_fault.py`: a caught fault runs once and keeps no log; one not caught in the chain and caught run again counts as caught and keeps the first run's output, not the second's; proved nothing twice is 3; not caught twice is 1.
- `one` with a stand-in GameTest run that passes: not caught, and the run's whole output is in the kept file.
- Faults (against `tools/test_fault.py`, now that it can be one): a chain that never runs a miss again, a second run that does not decide, and `one` keeping no output: 3 of 3 caught.
- `docs/known-issues/L211.md` says the rerun is now the tool's, and to read the log the next time it happens; the list rebuilt.

## Decided alone, yours to undo
- `t1129a-da-fault-chain-again`: a missed chain fault is run again by the tool and the second run decides, instead of the person rerunning it alone; it costs one more run of that test only when a fault in a chain is missed, and keeps the evidence that was lost before.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
