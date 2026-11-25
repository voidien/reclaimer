## body-in-the-way: a block refused by your own body says so (2026-11-24)
- **What a player met (replay of `vrfirst6`, thirteenth sitting, finding 20):** an Oak Log used on the Scaffold under the Fabricator did not go down, twice, and nothing said why. The Mech floated half inside the spot; after backing off 0.9 of a block the log went down. The game refuses a block that would overlap an entity, in silence.
- **The change (`nanite/BodyInTheWayHint`):** on the server's use of a block's face with a block in the hand, when the spot the click would fill has room for a block and the block's plain collision shape there overlaps the player's own box, the action bar says "Your own body is in the way: back off a little" (`message.void_reclaimer.place.body_in_the_way`). A hint only: no rule changes, and a block whose spot is clear draws no line.
- **Test:** `NaniteGameTests.aBlockUsedWhereTheBodyStandsSaysSo`: Scaffold on the top of the block under the feet draws the line, on that block's far side it does not, and a stick does not.
- Design doc: `docs/design/replicator-and-tools.md`, beside "A block used at nothing".

Seen to fail: with the line never given (`own && false`), `aBlockUsedWhereTheBodyStandsSaysSo` fails with "Scaffold used where the body stands says null".

## Decisions pending (for the owner)
- **(n1124f-body-in-the-way) "Your own body is in the way: back off a little" when a block is refused by the player's own box (default taken alone, 2026-11-24, built).** Before: nothing was said. Keep, reword, or take it out.
