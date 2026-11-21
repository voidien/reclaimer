## `debug far N` names the node that heard the body, and what a storm took (2026-11-20, `debug-far-chain`)
This finishes the owner's approved idea `n1117a-debug-farscreen` (the ideas page, 2026-11-19). `debug far N`, built on 2026-11-19, opened a row from chat with the reading's strength and the nodes on its chain. Two things were left because `RelayGraph.Reading` kept neither: which node reached the body, and what a storm took.
- `link/RelayGraph.reachVia`: `reach`'s reading, plus the node on its chain that heard the body (`Via`). The search shared by `signal` and `reach` now carries each chain's first node along with its hop count. `reach` and `signal` give the same readings as before (`RelayGraphTest`).
- `link/Signal.chainFromBody`: the reading from the body as the far open reads it (`BodyChain`), with:
  - the reading before a storm;
  - the storm's share where the machine is;
  - the reading after;
  - the first node, and whether it is the seat the shell is linked from.

  `fromBody` now builds its graph through the same helpers (`bodyNodes`, `bodyStorm`, `stormed`), so the readout and the far open read the network the same way.
- `debug/FarScreenReadout`: the reading line ends with, for example, "; the body heard by the node at 179100.5 80.5 -383.5 (range 256); no storm", or "; a storm takes 0.60 of it, strength 1.00 before".
- Debug only: nothing saved, no packet, no config key, no new command. `docs/debug-commands.md` has the longer `debug far` row, and `docs/approved-ideas.md` strikes the row as built.
- Tests:
  - `RelayGraphTest.aBodysChainSaysWhichNodeHeardTheBody` (unit) covers: a chain of three; across a bridge; of two nodes hearing the body, the one on the stronger chain; none; `reach` unchanged.
  - `FarScreensGameTests.debugFarWalksEachGateAndOpensARowFromAfar` now reads the first node by its place and range, "no storm" with clear weather, and under an ion storm the storm's share and the strength before it.

Seen to fail (`tools/fault.py`, 2026-11-20): 3 of 3 caught.
1. A chain's first node not carried along (`first[to] = to`): `RelayGraphTest.aBodysChainSaysWhichNodeHeardTheBody` got the relay at 50 for another.
2. The storm line given the strength after the storm: the debug far test's storm check failed.
3. `BodyChain.clear` already stormed: the same check failed.

Not seen in a client: the change is the chat lines of a debug command, which the GameTest reads word for word.
