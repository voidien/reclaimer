## Tools: a fault chain prints alike cut lines whole on its own (2026-12-10, `fault-full-on-differ`)
- In a chain run without `--full`, `tools/fault.py` remembers the cut failure lines of each caught fault; when a later caught fault prints the same cut lines (two faults told apart only past the 200th character), it prints "Same cut lines as fault N; both whole:" and both faults' lines whole, so nobody reruns a several-minute chain with `--full`. A unit, GameTest or tool fault alike (`one`, `one_tool`); nothing outside a chain, under `--full`, or when no line was cut. The tool docstring and `docs/debug-commands.md`'s rows for `fault.py` and `test_fault.py` say so.
- `tools/test_fault.py`: two alike GameTest faults print both whole (first fault's, then the second's, after the cut lines); three set each later one beside the first; faults that differ within the cut, one fault alone, lines short enough not to be cut, a fault run outside a chain and a run under `--full` print nothing more; a tool chain does the same through `one_tool`; a chain leaves no fault number behind.
- Fault check (`tools/fault.py "tool python3 tools/test_fault.py"`, in the ship's hold with `--faults`), 5 of 5 caught: nothing remembered, `one`'s call dropped, `one_tool`'s call dropped, uncut lines no longer skipped, the chain's number left set after it.
- Closes: n1201g-fault-full-on-differ (its "Base of" line in `docs/debug-tools-backlog.md` goes too, with the one `gametest-prev-ring` left behind)
- Not seen in a client: a tool change.

## Decisions pending (for the owner)
- (Decided alone: tools.) Only caught faults are compared, as the idea said; a missed fault's lines stay cut (it is rerun anyway, and its first run's output is kept in `build/fault-chain-N.log`).
