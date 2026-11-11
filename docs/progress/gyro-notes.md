## Compact Gyro: the tooltip seen in the client; the new size class waits on its questions (2026-11-11)

- **Seen in the headless client:** the Compact Gyro's tooltip reads "Utility module · Tier 1 · Mass 0.15", "Turn rate +0.05", "Roll +90° a second on a Drone or Mech". That closes the tooltip half of the gyro entry's known issue; the feel of a 270 degree roll is still the owner's to try.
- **A new size class above the Mech** (the owner's answer of 2026-11-11, row `n1111d-titan-mech`: "A new class above the Mech instead, and the Titan stays a ship"): no code. Its 14 questions (name, size, role, rank, how the body is made, art, walking, turning, hit box, decks, unlock, shell and Core Kit, the Titan, when) are the second section of the running decisions page, rows `n1111g-*`.

## Ideas for the owner
- **A debug command that prints an item's tooltip as text** (for example `/void_reclaimer debug tooltip`, for the held item): checking the gyro's tooltip took a client start, an inventory screenshot to find the slot, a hover and a second screenshot. With the command it is one line in the log, for any item, and a test could read it too. Not built.

## Decisions pending (for the owner)
- **The new size class above the Mech:** 14 questions on the running decisions page (rows `n1111g-*`). Default until answered: nothing is built, and the Titan is untouched.
