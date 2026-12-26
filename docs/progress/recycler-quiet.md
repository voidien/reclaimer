## Machines: the Recycler is silent while it works (recycler-quiet, 2026-12-26)
The owner's answer to row n1226m-recycler-sound: "Only the end of each item, silent while it works", with the note "Grindstone and gravel".
- **What changed:** the grindstone no longer sounds once a second. As each item is used up, the grindstone and the fall of gravel play together, once. Both sound ids stay (`recycler_grind`, `recycler_done`), so a resource pack can still change each; only the second has a subtitle, "Recycler finishes an item".
- The lights are kept as built (row n1226m-recycler-lit, answered as recommended).

Tests: `RecyclerGameTests.aRecyclerIsLitAtWorkAndHeardAsAnItemEnds` (it was `aRecyclerIsLitAndHeardWhileItWorks`). Seen to fail (`tools/fault.py`), 2 of 2 faults: a grind in the middle of an item; no grind at its end.

Not seen in a client: a sound only, checked by the packets a player is sent.
