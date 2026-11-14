# A slow spin at an unlocked Helm keeps turning (i042)

A test-only PR that closes i042 ("slow spins stop by themselves": a ship under about 8 to 13 degrees a second once stopped dead about 2 s after the last torque, even with the RCS lock off). The new GameTest `ShipKeeperGameTests.aSlowSpinAtAnUnlockedHelmKeepsTurning` builds a 5 x 5 deck at X 4,800 with a Helm and a charged Reaction Wheel Gyroscope, seats a pilot with the dampener and the RCS lock off and no key held, and spins the deck at 0.2 radians a second (11 degrees) about its up. Ten seconds later it has turned 2.0000 of 2.0000 radians. The gyroscope could stop that spin in under a second, so a Helm that held the turn would show.

What it measured: Sable no longer puts a piloted ship to sleep at these speeds. The keeper (`ship/motion/ShipKeeper`) gave nothing back at 0.2 rad/s, and at 0.05 rad/s neither (0.4993 of 0.5 radians turned) with a pilot seated, though it does on a bare deck (`aSlowSpinKeepsTurning`). So at a Helm the spin is kept by Sable staying awake, not by the keeper.

Fault checks (`tools/fault.py`, cold): the Helm steering as if the lock were on (`steer` without its idle-and-unlocked return, and `true` for the lock in the `AimController.Request`) was **caught**: the gyroscope stopped the spin, 0.11 of 2.0 radians. Telling only the keeper to let the turn rest (`holdTurn` ignoring the lock) was **not caught**, as expected now: a piloted ship isn't put to sleep, so the keeper's rest has nothing to act on.

`docs/approved-ideas.md`: i042 removed from "Build it".
