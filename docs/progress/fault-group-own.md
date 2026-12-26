## Tools: the grouped fault check says which fault made each test fail
The owner's Build it of 2026-12-26 on `q-c2z2w`: on 12-25 two faults shared one server run, and one was called caught when the other had broken its test.

- `tools/fault.py --group` now runs a group's tests several times, each time with another part of the faults in, so that of any two faults some run has the one in and the other out. A fault is caught only when a test it names failed with it in and passed in every run without it. What another fault breaks too, what was not caught, and what a run that crashed or did not compile leaves open runs alone.
- **The price:** 5 or 6 faults take 4 runs, 7 to 10 take 5; it was 1 run for up to 8. Fewer than 5 would save nothing and run one by one. Nobody has to read the lines to tell whose failure it was.
- Two faults in one source file can share a group again (they were kept apart since 2026-12-23), since the runs tell them apart; two on the same text cannot.
- A test that another fault, or two others together, break too is never put down to its own fault here: that fault runs alone.
- **Tried on real faults:** the nine of `recycler-rules` in 10 server runs besides the baseline, 4 of them shared by six faults and one a second try; 8 caught. The ninth (the Andesite Propeller taken off `#void_reclaimer:never_recycled`) broke nothing of its own, but another fault in its group failed the same test, so the old check would have called it caught. It is right that no loop test needs that line: the propellers are refused by the owner's answer, not for a loop.
- Tests: `tools/test_fault.py` replays the mistake of 12-25; seen to fail with six faults of its own.

Not seen in a client: nothing a player sees; a tool only.
