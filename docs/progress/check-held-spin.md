## Tool: mp.sh check-held can turn the deck (2026-12-12, check-held-spin)

- From held-release-grace-tight's review (a LATER finding): the let-go grace reads the frame's carry as a straight line, so on a turning vessel under lag a lagging packet could fall off that line by more than the slack and be pulled back. `tools/client-test/mp.sh check-held --spin DEG` also turns the deck at DEG a second about the world's up (`debug shipspin 0 DEG 0`) after setting its speed, so that case can be run before the play test. The parser is now `check_held.build_parser()`. Listed in `docs/debug-commands.md`.
- Tests: `tools/test_check_held.py` `SpinTest` (the spin sent after the speed; none by default). Seen to fail (`tools/fault.py`): 3 of 3 caught (the spin never sent, sent about the wrong axis, always sent).
- Not seen in a client: a tool's option (its run is a separate check).
- Ref: `check-held-spin`.

## Decisions pending (for the owner)
- None.
