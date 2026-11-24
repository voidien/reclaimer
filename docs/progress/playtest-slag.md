## Playtest, a first piece of leg eleven: where the slag is after First Green, and how a Mech digs it (2026-11-23, playtest-slag)

**Why:** `first-green-on-paper` says each of a pulse's 16 slurry mixes takes an Ashen Slag block, which only Ruined Earth has, and that nothing of the chain had been played. This is the first piece played: getting the slag. About twelve minutes in the client (`vrstar1`, survival, the Mech beside its Spire tower in the restored sector), nothing given by command (the view was aimed by `/tp` three times, and one of those moved the hovering Mech two blocks). The rest of the leg (water, oxygen, the Catalyst Core, the slurry itself) is not played.

**What was seen:**
- **The pulse restores its whole sector, to the edge and no further.** Around the tower the ground is grass over dirt over stone: no slag at any depth looked at (y 64 down to 10 under the Mech), and grass still 180 blocks north of the Spire and 110 west of it. The sector is the 256-block square, not the sweep's 236-block circle: at x 0, 20 blocks east of the Spire, the grass stops on a straight line and Ashen Slag begins, three or more blocks deep (y 66 to 64) over stone at y 62. So after First Green the nearest slag is at the sector's edge: 20 blocks from this tower, up to 128 from one in a sector's middle.
- **A Mech does not step up one block.** Walking east it stopped against a one-block ledge after two blocks; Space lifted it over (thrusters, HOVER on the HUD).
- **Hovering, a slag block takes about 9 to 10 seconds; standing, about 2.** With the Mechanical Drill in hand, hovering two blocks up with a steady aim: a hold of 5 seconds broke nothing, a hold of 10 broke the block (four earlier holds of 4 to 9.6 seconds broke nothing either, but the aim sat on the line between two blocks). Landed beside it: 1.4 seconds did not, 2.4 did. That is vanilla's rule for a player off the ground (a fifth of the speed), which `space/ZeroGMining` cancels in zero-G only; on Earth a hovering body digs at a fifth and nothing says so. Ashen Slag has hardness 1.2 and no tool tag, and the times fit a bare hand's (1.8 seconds on paper), so the drill seems to add nothing to it.
- **The drops stay where they fall.** From a hover the three blocks lay in their holes, out of reach; walking onto them picked them up: "ashen_slag x3" in the pockets.
- **Landing with Shift cost 2.9 health** (20 to 17.1; it was back at 20 a minute and a half later), as an earlier leg saw.
- **On paper from this:** the 16 blocks one pulse needs are about half a minute of digging on foot at the sector's edge, or two and a half minutes from a hover with a landing to collect. Getting the slag is the short part of the pulse's bill; it is one pocket of the Mech's 36.

**Where the world stands:** `vrstar1`, the Mech at 1.4 66 453.5 in a three-block trench on the sector's east edge, health 20, 3 Ashen Slag in its pockets, three slag blocks gone at 0 66 452, 0 66 453 and 1 66 453. Client stopped.

**Known issues:** none new. The slow digging from a hover is asked as a row, not listed as a bug: the rule is vanilla's and the mod chose to cancel it in zero-G.

## Ideas for the owner
- (n1123n-hover-dig-speed) **A body hovering on Earth digs at a fifth of its speed, and nothing says why** (seen above): `ZeroGMining` gives back vanilla's off-the-ground penalty only where there is no gravity. A body held up by its own thrusters on Earth could count the same way, or the action bar could say "Land to dig at full speed".
- (n1123n-sector-edge-shown) **Nothing shows where a restored sector ends** until the grass stops: the Spire's readout could name the sector's corners, or the HUD's Restoration line the way to the nearest unrestored ground, since that is where the next slag is.
