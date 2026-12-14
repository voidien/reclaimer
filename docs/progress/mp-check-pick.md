## Debug tools: mp.sh check-pick (2026-12-13, mp-check-pick)
- `tools/client-test/mp.sh check-pick [--lag MS] [--speed BPS] [--presses N] [--keep]` (`check_pick.py`): dampener-frame-pick's LAN check (`pick_lan.py`, 2026-12-12) as one command, the owner's Build it on `n1212c-idea-mp-check-pick`. Dev, let go from the orbiting deck under 150 ms lag, presses the dampener key twice at each of three spots (just past the frame's 48-block edge, 2 s of S further out, past 64 aimed away); each press's pull backs within 3 s from `debug speedcheck`, then PASS or WARN.
- It reuses `check_held.py`'s speed-check parser, console and mp.sh runner; its reading of `debug flight` and its PASS/WARN rule are pure, in `tools/test_check_pick.py` (12 tests, in `tools/verify.sh` and the light list).
- Found while building it: `pick_lan.py` took "no ship" in `debug flight`'s frame line for "no frame", and a framed line off the deck ends "Sable counts the body as on no ship", so its creep to the edge stopped at once; `check-pick` looks for "no ship's frame" (`ShipFrame.describe`).
- Seen in two real runs (`~/Projects/reclaimer-audit/solo-1213a/mp-check-pick/`): with the deck sped to 20 b/s, as pick_lan.py did, the let-go body fell behind at about 10 b/s and the frame dropped before any spot was reached, so the default keeps the deck on its orbit; then Dev backed to 44.4 blocks, crept to the drop at 48 and pressed there, 0 pull backs in 6 presses. pick_lan.py's 56-block spot (the key's reach on dampener-frame-pick) is timed instead (2 s of S past the drop): no readout gives the distance to a vessel once its frame has dropped.
- Tests: `tools/test_check_pick.py`, 12 pure tests (the frame line and distance read off `debug flight`, a framed line not read as no frame, PASS and the four WARNs) plus mp.sh's usage and dispatch; seen to fail with the old "no ship" match (the framed-line test) before the fix.
- Left: the timed spot 2 is not seen in a run yet (run 2 used the older 56-by-distance spot, which found no frame and pressed at once); no readout gives the distance to a vessel without its frame.
- Closes: n1212c-idea-mp-check-pick
- `docs/approved-ideas.md`: the owner's Build it `n1212c-idea-parked-helm-holds-catchup` struck as built (merge ae69b26b0, 2026-12-12): its note named no Closes line.

## Decisions pending (for the owner)
- None.
