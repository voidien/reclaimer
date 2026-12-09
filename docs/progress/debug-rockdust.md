## Tooling: debug rockdust says how a block is mined and what dust it gives (2026-12-09, debug-rockdust)

Built under the owner's standing yes for read-only debug commands (2026-11-16), from the debug-tools backlog, when the stretch's approved work was used up.
- `debug/RockDustReadout`: `debug rockdust <pos>` and `debug rockdust id <block>` print a block's tags (needs a drill, ore, rich rock, asteroid rock), its `rock_dust` data map entry (kind and yield, "none", or a kind no pack registers, which is ground for no dust), the dust one grind gives with the config's `drillDustYield` and `richRockDust` ("One grind gives 3 void_reclaimer:metallic (drillDustYield 0.5 x yield 2 x richRockDust 3)"), and what the running player's active tool does to it: ground to dust, comes out whole, or refused (no digging tool, no energy). A block outside `#void_reclaimer:needs_drill` says it breaks as any block does. Read-only.
- `asteroid/Drilling`: the grind rule of `onBreak` (ore unless the tool takes it whole, rich rock by any tool, plain asteroid rock by a tool that grinds) and its dust sum moved, unchanged, into `Drilling.ground` and `Drilling.dustYield`, so the readout and the break use the same rule.
- `docs/debug-commands.md`: a row for it; `docs/debug-tools-backlog.md`: its line goes.
- Closes: n1201d-debug-rockdust
- Tests: `RockDustReadoutTest` (unit, 6): the grind rule case by case, the rich multiplier, and the readout's lines. Seen to fail: `tools/fault.py` let a grinding tool grind drill rock outside the asteroid tags: the test failed, 1 of 1 caught.
- Decided alone: the `id <block>` form reads a block's default state, so a pack maker can check a block with none placed (row n1209m-da-debug-rockdust).
- Not seen in a client: a debug command's chat lines, which no player reads in play; the unit test checks them word for word.
- Known issues: none.
