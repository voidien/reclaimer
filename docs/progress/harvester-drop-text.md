## The Matter Harvester and the Mining Laser say how to get their drops (2026-11-22, `harvester-drop-text`)
In deep space nothing pulls a dropped item to the player: the Matter Harvester's blocks, and the ore the Mining Laser takes whole, hang where the rock was, and a player who mines from a few blocks off cannot reach them. The tooltips and the Replicator's lines said only "lets the blocks drop as items" and said nothing of the laser's ore. The Omen saw it in its survival run (2026-11-22) and asked for the text; this is it, three lang lines and a test. No code changed.
- **Matter Harvester**, tooltip and Replicator line: "... lets the blocks drop as items. They hang where the rock was: fly through them, or draw them in with a Tractor Beam." The Replicator's line puts the drop first, since its detail box shows two rows.
- **Mining Laser**, tooltip only: "... Ore drops whole: a Tractor Beam draws it in." The laser grinds rock to dust (no drop); only ore comes out whole (`Drilling`, `takesOreWhole`). Its Replicator line is long already and its detail box would cut the new sentence, so it is left as it was.
- **No numbers.** The Tractor Beam's reach is a config, so the lines name the item and not the reach.
- **Test.** `DescribedItemTextTest.aToolThatLeavesADropSaysHowToGetIt` reads the generated lang: each of the three lines names the Tractor Beam by its own lang name, and the Harvester's two say the drops hang where the rock was. The existing length test (170 characters) covers the tooltips.
- **Docs.** `docs/design/machines-and-materials.md` ("Mining") says the Harvester's drop hangs.

Seen to fail (`tools/fault.py`, 2026-11-22): 6 of 6 caught, each by its own message of `aToolThatLeavesADropSaysHowToGetIt`.
- The Harvester's tooltip without its second sentence: "does not name the Tractor Beam".
- The Harvester's Replicator line without it: the same message, for `replicator.void_reclaimer.description.matter_harvester`.
- The laser's tooltip without its sentence: "does not name the Tractor Beam" for `mining_laser.tooltip`.
- The Harvester's tooltip with "Magnet" for "Tractor Beam": caught, the item is not named.
- The Harvester's Replicator line with "They float about" for "They hang where the rock was": "does not say the drops hang where the rock was".
- The laser's tooltip with "Magnet" for "Tractor Beam": caught.

Not seen in a client: the three lines on a stack and in the Replicator's detail box (whether the Harvester's two rows keep the Tractor Beam sentence). The test reads the generated lang file.
