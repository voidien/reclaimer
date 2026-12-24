## 2026-12-24: quitting on a moving contraption or in a minecart aboard (`quit-on-contraption`)
- A player who logged out in a seat that a running bearing or piston carries aboard a ship was saved with the whole contraption, and it left the ship with them. The login then made both again in the ship's plot, millions of blocks out. Now they get off it as they log out: it stays aboard with its blocks, and they come back at their place beside it, wherever the ship has flown to. The same holds for a minecart, and for a server's stop.
- Their save keeps the ship and their place on it until they are back (`void_reclaimer:rode_aboard` in the player's own data; one without it reads as before). The ships are written as they log out, so a crash right after loses nothing.
- Narrows the known issue `seat-on-contraption-login`: a crash while they still ride it saves them as before.
- Tests: `HeldLoginGameTests.aPlayerOnAMovingContraptionLogsOutBesideIt`, `aPlayerInAMinecartAboardLogsOutBesideIt`; both fly the ship 480 blocks on and unload it while the player is away.
- Not covered by a test: the server's stop, and one who logs out in the very tick they got on (read in the code).
- Known issue, new: one who quits in a plain Create seat may come back aboard standing (`docs/known-issues/seat-back-tracked-rider-stands.md`).
- Reviewer: two must-fixes, both taken: the player was left behind when the ship flew on, and a server's stop saved them with the vehicle. Its three smaller ones are in too.
- Not seen in a client: a login puts the player beside what they rode; nothing new is drawn.

## Decisions pending (for the owner)
- (n1224a-da-quit-riding) Quitting in a minecart or on a moving contraption aboard a ship puts you beside it at the next login, not on it. Default taken: beside it. The player's save holds the ship and the place until then.

## Ideas for the owner
- (n1224a-idea-tracked-test-player) **A test player that Sable tracks to a deck, as it does a real one.** Login tests would then cover the way most players come back aboard; today they cover only one who floated in. Test code only.
