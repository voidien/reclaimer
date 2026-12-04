## Tools: test_fault.py's stale-.pyc check forces the same-second write instead of racing the clock (2026-12-04, fault-test-utime)
- From a check of the merged fault-no-pyc PR (Opus high, 2026-12-04): the stale-.pyc block of `tools/test_fault.py` waited for the first 0.3 s of a second and assumed its writes and four Python starts fit in the rest. On a loaded machine the second rolled over, the writes no longer shared a second, and the test passed even with `write_apart`'s fix taken out.
- Now, for that block only, `Path.write_text` keeps the file's modification time across the write (put back in a `finally`), so every fault, restore and rewrite lands in the second of the text before it, whatever the clock does. The `os.utime` to the current second, which tried to line the restore up with the fault's `.pyc`, is gone: the kept time does that.
- Seen to fail (tools/fault.py through tools/light.sh): 2 faults, each caught: `write_apart` without its second moved on ("a rewrite within the second kept the modification second"), and without both its `.pyc` drop and the move ("the fault ran as the good code: its .pyc was trusted"). No player text, no game code.

## Decisions pending (for the owner)
- None.
