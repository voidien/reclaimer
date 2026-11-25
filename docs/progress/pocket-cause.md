## pocket-cause: why a Mech let go in a dug pocket cannot leave (2026-11-25)

The owner's answer of 2026-11-24 evening to `n1124f-pocket-relief`: "Build it: find the cause in a client check, fix it if it is a plain bug". The check is done; the cause is the rule and not a plain bug, so nothing is built and the choice goes back to the owner. Docs only.

**The check** (a copy of the replay's world, the Mech put at the third pocket's feet by `/tp`; the replay's own world untouched):

- The Mech is scale 1.2: a box 0.72 wide and 2.16 tall. Put in the pocket it was held at once by the rock (the hold rule, 20% of normal pull, leaning 32.6 degrees off the face).
- The blocks round it, read one by one: a shaft one block wide, three blocks of air under a solid roof, open to the west only over a lip one block high.
- Space held: "not held" within a second, the box upright again and pressed into the shaft. It rose until its top met the roof and stopped: the way west is 2.00 blocks tall there and the body 2.16. Sideways keys either moved it a third of a block or put it back on the floor, held again.
- One roof block taken out by a command: Space carried it up and out.

**The cause.** No block holds the body, so the server's relief (`BodyHarm.relieve`, for a body in blocks) has nothing to do; the T14's test of 2026-11-24 had the body inside blocks, which is why it passed. Held, the Mech's box leans with the rock's pull, and it digs and walks through shapes its upright box does not pass. Let go, it is boxed in by its own hollow, here by 0.16 of a block.

**What hid the way out in play.** Space thrusts along the view's up, not the world's: with the view tipped up at the open sky, Space pushed the Mech sideways into the wall (in open space the same press moved it 17 blocks sideways in 5 seconds). And the tool picked was the Tractor Beam, which mines nothing; the Harvester would have opened the roof block.

The known-issues line is rewritten with the cause.

## Decisions pending (for the owner)

- (n1125a-pocket-boxed-in) **A Mech let go in its own dug pocket is boxed in: which fix?** The cause is the rule (a held box leans, a free one is upright), not a bug. Default taken: nothing built. The choices: a hint when a freed body presses thrust for three seconds without moving ("Boxed in: mine the rock overhead"), which I would build first; or letting go lifts the body to the nearest spot with open space above it, through rock if need be; or both; or leave it.
