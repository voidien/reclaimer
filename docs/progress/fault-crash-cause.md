## Tools: a fault that proved nothing names the crash (2026-12-18, fault-crash-cause)

The owner's Build it on n1217q-idea-fault-crash-cause: a fault that crashed the server said only "no test ran", and finding the crash took a log hunt (drone-rows-unload).

- `tools/fault.py`: when a GameTest or unit run proves nothing because no test ran or it ended with no result, the message adds "It died of NAME: message, at Class.method(File.java:N)": of the exceptions in the run's output (a `Caused by:` included), the first with a stack frame in a file the fault edits, else the first with a frame under `com.voidreclaimer`, else the first exception and its first frame (`crash_cause`, `died_of`). A run that names no exception reads as before.
- A tool's run is unchanged: it was already read from its traceback.
- Tests: `tools/test_fault.py` (the frame order, a bare exception, no exception, and `fault.one` on a crashed run); faults: the faulted-file preference, our-frame preference, the frames left unread and the line left out (4 of 4 caught).

Not seen in a client: a tool only.
Left: a crash written only to the server's `latest.log` and not to the run's own output is not seen; the GameTest runs print theirs to the output.

## Decisions pending (for the owner)
- None.
