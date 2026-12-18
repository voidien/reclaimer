# Ship thrusters

A computer sets a Chemical, Ion or RCS Thruster's or a Bio Engine's power with Create Propulsion's names, or with redstone as a player does (`redstone.setAnalogOutput(side, 0 to 15)`). A set power holds the thruster: redstone is not read and a Helm flies the ship with the other thrusters, leaving this one out (it neither commands it nor counts on it), until the computer calls `release()` or goes (turned off, rebooted, broken, unloaded or cut off); then it follows redstone again. The last computer to set it holds it, and only that computer's `release()` or going ends the hold. It holds as long as the computer is on, and is not saved: after a restart the thruster follows redstone. The power is the same throttle redstone gives, through the same firing: it burns the same fuel or energy, and with none it pushes nothing. A power out of range is clamped, as Propulsion's is: `setPower(20)` runs at 15, `setPower(-3)` at 0, and a huge number at 15 (it never wraps round to a small one); `setPowerNormalized(1.5)` runs at full and below 0 at 0. Only a power that is not a number is an error. (A reboot ends a hold too: each computer carries a nameless API of ours, `ComputerBootWatch`, that counts its starts and stops; its one function, `boots()`, is there only because CC warns of an API with none, and no script can reach it.)

- Chemical Thruster: `setPower(power)`; sets its power, a whole 0 to 15 like redstone (a fraction is dropped, as for Propulsion's); out of range is clamped to 0 or 15
- : `setPowerNormalized(share)`; sets its power as a share, 0 to 1, kept exactly; out of range is clamped to 0 or 1, not a number is an error
- : `getPower()`; the power it runs at now, 0 to 15: the computer's, else a Helm's, else redstone's
- : `release()`; gives it back to redstone; true when this computer held it
- : `getThrottle()`; the throttle it runs at, 0 to 1: the computer's, else a Helm's, else redstone's
- : `getForce()`; the force it pushes with right now
- : `isFiring()`; whether it is pushing
- : `getSpeed()`; shaft speed in RPM
- : `getTanks()`; its fuel tank: `{ { name, amount, capacity } }` in mB
- Ion Thruster, RCS Thruster: `setPower(power)`, `setPowerNormalized(share)`, `getPower()`, `release()`, `getThrottle()`, `getForce()`, `isFiring()`; as above
- Reaction Wheel Gyroscope: `getTurn()`, `getEnergy()`, `getEnergyCapacity()`; how fast it is changing the ship's spin now, degrees per second squared, and its Forge Energy
- : `setTurn(pitch, yaw, roll)`; orders a turn, each -1 to 1 as a Helm's axes (nose up, turn left, roll right) in the frame of a Helm facing the ship's own north; out of range is clamped to -1 or 1, not a number is an error. It holds until `release()` or the computer goes (or reboots), through the same rules as a Helm's order (its energy, the `gyroscopeTurn` switch, the rate, the reserve to stop, here on its own energy); a Helm steers with the other gyroscopes. No redstone
- : `release()`; gives it back to a Helm; true when this computer held it
- Airship Propeller: `isActive()`, `getThrust()`, `getAirflow()`; whether it is turning fast enough, and what it gives at this speed before the air's pressure (`getThrust()` by a computer's share; the goggles show the same, as the share is sent to every client)
- : `setPower(power)`, `setPowerNormalized(share)`; scales its push from none to full while the computer holds it (a whole 0 to 15, or 0 to 1; out of range is clamped, as the thrusters' is); with no computer it pushes fully, as always. No redstone
- : `getPower()`; the share it pushes with now, 0 to 15 (15 with no computer)
- : `release()`; gives the full push back; true when this computer held it
- : `getEnergy()`, `getEnergyCapacity()`; Forge Energy in the buffer, and its size
