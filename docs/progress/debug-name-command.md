## Debug tools: `debug name <pos>`, every place a block's name comes from (2026-12-06, debug-name-command)
- The owner's Build it on row n1205d-idea-debug-name-command (answered 2026-12-06). Read-only.
- **What changed:** `debug/NameReadout` and `/void_reclaimer debug name <pos>` (`command/ModCommands`): the name `BlockNames.name` reads, then the block's `NamedBlock` name, `Nameable` custom name, unconsumed `minecraft:custom_name` component and the name its drop would carry (`Block.getDrops`, nothing dropped). Listed in `docs/debug-commands.md`.
- **Tests:** `NameReadoutGameTests.theNameReadoutSaysWhereABlocksNameSits` (a renamed chest, a renamed bell, a plain stone; X 788_000).
- **Seen to fail:** FAULT_RESULT
- Not seen in a client: a chat readout; its lines are the test's.
