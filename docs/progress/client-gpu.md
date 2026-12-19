## Tools: client-gpu, the test client's frame cost on the graphics card as a second number (2026-12-19, client-gpu)

The owner's Build it on `n1218i-idea-client-gpu` (the test client draws with llvmpipe, so upload costs may read much higher than on a card).
- Closes: n1218i-idea-client-gpu
- `quick.sh start --gpu [world]` and `look.sh --gpu`: the client draws on the graphics card through VirtualGL, as `VR_GPU=1` already did (since the perf A/B of 2026-12-10; `-PvglGpu`, docs/machine.md), now as a flag.
- `quick.sh framecost` ends with what drew the frames, from the game's log: the card, or llvmpipe in software with the hint of `start --gpu`, so a number is never read as the other's.
- Listed in `docs/debug-commands.md` (start, framecost and look.sh rows).

Tests: `tools/test_quick_measure.py` (the renderer said for llvmpipe and a card; nothing when none is logged). Faults: 1 in `~/Projects/reclaimer-audit/solo-1219b/client-gpu/faults.txt`.

Not seen in a client: a real `start --gpu` run with a framecost was not made in this branch; VR_GPU=1 itself was measured on 2026-12-10.

Known issues: none.

## Decisions pending (for the owner)
- None.
