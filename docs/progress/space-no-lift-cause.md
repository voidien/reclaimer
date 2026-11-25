## space-no-lift-cause: why Space did not lift the Mech off the giant rock (2026-11-25)

Docs only, a correction to `replay-1125b`, from checks in a copy of the save after play. That note said a Mech in a pit on a giant rock is not let go by Space even with its energy full. The energy was not the matter, and it is two things:

- **The thruster switch was off.** X on foot switches a Mech's thrusters off, and my scripts had pressed X several times on the rocks; the save held `thrusters_off`. With the switch off Space is a plain hop, the hold never lets go, and the HUD says nothing: the speed and Dampener lines are gone and no word takes their place. With `debug thrusters on` the same Space let go at once. A player who brushes X on a rock is in the same place, so the missing word is the finding.
- **With the thrusters on, the pit still kept the body.** Space let go, and over 8 s of Space the Mech stayed pressed into the pit's wall and sank a fifth of a block; on release the rock took it back. That is the pocket trap of `pocket-cause` (Space thrusts along the view's up, into the wall), met here on a rock with a pull.

Which of the two held the Mech in play at 16:09 I cannot say: I read the hold only after each press was over. The earlier stranding on the night side (energy 25 of 250) may also have had the switch off for a part of it.

The known-issues line of `replay-1125b` is rewritten to this. My checks also changed the survival world a little: one `/fill` took 109 blocks out of the giant rock around the pit (made with the switch off, so it showed nothing), and a solar flare during it cost the Mech 9 health. The switch in the save is on again.

**Known issues** (the line in `docs/known-issues.md`, rewritten):

- With its thruster switch off a held Mech's Space is a plain hop, the hold never lets go, and nothing on the HUD says the thrusters are off.

## Ideas for the owner

- (n1125c-thrusters-off-word) **"THRUSTERS OFF" on the HUD while the switch is off**, where the speed line stands, with the key that turns them on; and the "Held by the rock: Space lets go" line names that key instead when they are off. Client words only. Not built.

## Decisions pending (for the owner)

- (n1125c-space-no-lift) **Reworded: it is not a bug in letting go.** Default taken: nothing built. What is left of it is the word above and the pocket trap's row `n1125a-pocket-boxed-in`, which this makes more pressing: on a rock with a pull the freed body is taken back each time.
