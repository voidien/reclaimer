## Fix: a ship the portal's far side can't assemble takes its crew along (2026-11-11)

A bug from the mod review of 2026-11-06 (`ShipPortalTravel`, after a failed assembly). A crossing takes the ship apart, sets its blocks beyond the far gate and asks Sable to assemble them. When that returned nothing, the code logged a warning and stopped: the ship was gone, its blocks lay loose in the other dimension, and the crew, already taken off their seats, floated where the ship had been.

- **Now** the crew is moved to their spots on the loose hull all the same, and each gets a red chat line: "The vessel came through the portal in loose blocks. Assemble it again." No seat, name, cooldown or velocity is given, since there is no ship to give them to.
- **Test seam:** `ShipPortalTravel.UNASSEMBLED_FOR_TESTS`, a set of ship names whose far-side assembly fails on purpose. Only the GameTest adds to it; there is no other way to make the assembler refuse a ship that fits.
- **GameTest** `aShipTheFarSideCantAssembleTakesItsPilotAlong` (aero suite, its own batch `ship_portal_loose`, X 118,000): the ship is gone in space, none arrives, the three stones, the Helm and the chest's 7 diamonds lie before Earth's gate, and the pilot stands at the loose Helm. It holds Earth's gate chunks (loose blocks in an unheld chunk came back as generated) and clears the landing spot before and after, because every ship arrives at Earth's one gate and a failed run's loose hull blocked the other crossing tests. Fault check: putting the early `return` back fails it with "the pilot stayed behind".

## Decisions pending (for the owner)
- **A crossing that can't be assembled:** the crew follows the blocks and is told in chat. The other way would be to check first and refuse the crossing, but the only check is the assembly itself, after the blocks have moved. Default until answered: as built.

## Known issues
- Whether Sable's assembler ever refuses a ship that fits is not known; the fix covers it if it does.
- A crew member standing on the hull lands on loose blocks under Earth's gravity; not seen in a client.
