## A body held up by its thrusters digs at full speed on Earth too (2026-11-23, hover-dig-speed)
**Asked by:** the owner's answer on the Running page, 2026-11-23 19:29, row `n1123n-hover-dig-speed`: "Build it: a body held up by its own thrusters digs at full speed on Earth too". This was the row's second option, not the recommended action bar line ("Land to dig at full speed"), so no line is added.

**Why:** the game divides a player's mining speed by five off the ground. In zero-G the mod has always undone that; over ruined Earth it did not, so in the playtest a Mech hovering two blocks up took 9 to 10 seconds for a block of Ashen Slag that takes about 2 standing, and nothing said why.

**Built:** `space/ZeroGMining` undoes the fifth for a body its own thrusters hold up (`heldUp`: it moves by its thrusters and is not in low power), wherever there is gravity: over ruined Earth and in a Gravity Generator's field. A body that only falls keeps the fifth: a Mech that has not engaged its thrusters, and any body out of power. The drops still fall to the ground, so a hovering body lands to collect them, as before.

**Defaults taken alone (on the Running page, `n1123o-hover-dig-choices`):**
- A Gravity Generator's field in deep space counts as Earth does: the rule asks whether thrusters carry the body, not which dimension it is in.
- Out of power is not held up: a body in low power falls, and digs at a fifth as any falling player does.

**Tests:** `ZeroGMiningGameTests.aBodyHeldUpByItsThrustersOnEarthMinesAtFullSpeed` (over ruined Earth: a Mech falling with its thrusters not engaged digs at vanilla's 0.2, engaged at 1.0, out of power at 0.2 again). The two older tests still hold (zero-G full speed; a player in the air of another dimension at 0.2).

Client look: (2026-11-23, a copy of the playtest world `vrstar1`, the Mech in its slag pit on ruined Earth) Space held 1.2 s lifted the Mech; it hung steady, off the ground, and was set at y 67.6 beside the pit, still hovering. Aimed at the top of the slag at 5 66 453 from 3.2 blocks, a 3.0 s hold of the dig button broke it, with the Mech off the ground before and after. The same dig took 9 to 10 s in the playtest. From 5.7 blocks the click reached nothing, as before.

Seen to fail: three faults, three caught (the rule without `heldUp`: "a Mech held up by its thrusters over Earth mined at 0.2"; without the power check: "a Mech out of power mined at 1.0"; without the thrusters check: "a Mech falling with its thrusters not engaged mined at 1.0", and the older test for a player in another dimension's air failed too).

**Known issues:** none.

- Closes: n1123n-hover-dig-speed
