## `debug anchor` with no position reads the Station Anchor you look at (2026-11-22, `debug-anchor-look`)
`debug anchor <pos>` reads a Station Anchor but needs its own position, and an Anchor on a station is in the station's plot, a long way from where it shows. `debug anchor` with no position reads the Anchor under the crosshair, which saves looking up where it is (`n1116z-debug-anchor-look`, "Build it" on the Running page, 2026-11-22; the owner's idea of 2026-11-16).
- Closes: n1116z-debug-anchor-look

- **The reply.** With a Station Anchor under the crosshair, the same lines as `debug anchor <pos>` and the same result, 1. Looking at another block it fails with `Look at a Station Anchor (within 256 blocks): you look at minecraft:iron_block at 1, 2, 3` (the block's id and where it is); at a creature, its name; at nothing, `you look at nothing`. The console has no crosshair and fails with vanilla's "A player is required to run this command here". `debug anchor <pos>` is unchanged.
- **Code.** `ModCommands.anchorLooked`, on the `anchor` node with no argument. It reads the look with `DebugReadout.target(level, eyes, look)`, the same ray the photo mode's debug layer uses (256 blocks), and hands a Station Anchor's position to the `anchorAt` the position form uses, so the two cannot read differently. No new ray and no new class.
- **Docs.** `docs/debug-commands.md`: the `debug anchor` row now gives both forms.
- **Tests.** `AnchorLookGameTests` (1, the command run for real as a game master player): an Anchor on a deck in a ship's plot, the player looking at it from the world, says what `debugLines` says and gives 1; looking at an iron block twelve blocks east, it fails and names `minecraft:iron_block` and its position; looking straight up, it says it looks at nothing.

Seen to fail (`tools/fault.py`, 2026-11-22): 7 of 7 caught, each by the message that names it (all GameTest, `AnchorLookGameTests`).
- the Anchor read is at the origin and not where the player looks: "looking at the Anchor: ... No Station Anchor at 0, 0, 0";
- any block looked at is taken for an Anchor (the `instanceof` check dropped), or its position is left out of the miss: "looking at iron: ... No Station Anchor at 447012, 230, 0" and the iron block's position missing from the line;
- the `debug anchor` with no position runs nothing and gives 1: "looking at the Anchor: Said[result=1, lines=[]]";
- looking at nothing says "something", the look starts at the feet and not the eyes, or the hint says "Look at something": "looking at the sky" reads wrong, "looking at the Anchor ... result=0", and "Look at something (within 256 blocks)" where "Look at a Station Anchor (within 256 blocks)" is wanted.

Not seen in a client: the lines in the chat (the tests read the lines the command sends, not how the chat wraps them), and the look from a real client's camera (the test turns the server player, which is the same eye and look the command reads).

## Decisions pending (for the owner)
- `t1122c-anchorlook-choices` (taken, not asked): **the look is the photo mode's ray (`DebugReadout.target`), not a new raycast**, so what the command finds is what the photo mode's overlay finds, an Anchor on a station in its plot included. **It needs a player**, so the console fails with vanilla's message and the position form is still there for it. **Looking at something that is not an Anchor says what it is** and where, so a miss reads as a miss and not as "no Anchor" with nothing to go on. **The old `debug anchor <pos>` is unchanged.** The default taken is to keep all four; say if the look should find an Anchor behind a block it looks past, or reach further than the photo mode's 256 blocks.
