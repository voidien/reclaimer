## Ships: a mob's hard landing pushes the deck too (2026-11-11)

The owner's answer on the running decisions page ("Mobs too, with a mass by their size") to the landing push of 24d4c2ba.

- `Holds.fallAndStep` hands every server-side landing on a ship's own blocks to `ShipPush.landed`, not a player's alone. A mob falls through its own tick (`Holds.travel`), so its fall is the server's own sweep and the air-time cap holds as it does for a player.
- `ShipPush.landingMass`: a player's body its own mass; a `Mob` its box's volume in blocks (width x width x height, `ShipPushMath.mobMass`) times the new common config `mobPushMass` (1.0: a cow is 1.1, a pig 0.7, about a Drone); anything else that lives (an armour stand) nothing. `bodyPushMass` 0 still stops every push.
- A shell or a wreck (`BodyHost`) pushes with its body's mass.
- From the review: a mob's landing speed is held to how fast the server really moved it down (`Hold.sweptDown`), so a mob that brakes its fall (a chicken) lands softly; and a fall that something pushed up the frame since the mob last stood (`Hold.powered`: a slime's or magma cube's hop, which the held-jump mixin does not stop, or a knock) pushes nothing. Without that a caged magma cube drove a ship for ever.
- `ShipPushedEvent` holds a `LivingEntity`: new `getEntity()`; `getPlayer()` is null for a mob's landing (documented; `docs/design/extension-points.md`).
- Tests: GameTest `HeldPlayerGameTests.aMobsHardLandingPushesTheDeckByItsSize` (nothing from an armour stand, a cancelled cow or a cow thrown up off the deck; a calf pushes, a cow over three times harder; fault-checked: a zero mass, the mobs-only gate, the powered-fall gate, a mass that ignores size); unit `ShipPushMathTest.aMobWeighsItsBoxsVolume`.

### Known issues
- A mob that walks off a ledge of two blocks or more inside a ship pushes it as a player does (the ledge drive, asked on the running decisions page): a mob farm that drops mobs onto a deck is a small free drive along the ship's down.
- Items, helper drones and armour stands still push nothing.
- The reviewer ran once; its findings are fixed except these, left on purpose: an addon listener written before today that calls `getPlayer()` without a null check would throw inside a mob's tick (no addon uses the event yet; documented); a landing pushes at full strength whatever block it lands on (slime, hay), as a player's does; a rider's mass is not counted.
- No test of its own: `Hold.sweptDown` (a braking mob), a `BodyHost`'s mass, and a held slime's real hop (the test throws a cow instead).
- Held slimes and magma cubes still hop, along the world's up: `Slime.jumpFromGround` never calls the method `HeldLivingEntityMixin` cancels. It moves no ship now, but they hop the wrong way on a turned deck.

## Ideas for the owner
- **`debug pushes`** (the reviewer's): the last few pushes on the nearest ship: who, mass, speed, impulse, cancelled or not. Nothing in `docs/debug-commands.md` shows pushes today.
- **A GameTest "a caged magma cube does not drive the deck"** (the reviewer's): a real size-4 magma cube, goals kept, 400 ticks on a sleeping deck; it would also catch any later mob whose jump the held-jump mixin misses.
- **A budget of landing push per ship per second** (the reviewer's): caps any free drive, known or not, if mob farms on ships become a thing.
- **Stop held slimes hopping along the world's up** (a mixin on `Slime.jumpFromGround`), or turn the hop to the frame's up.

## Decisions pending (for the owner)
- **A mob's mass for the landing push (2026-11-11).** Default taken alone: `mobPushMass` 1.0 for each block of a mob's box, so a cow counts about like a Drone body. On the running decisions page (`n1111l-mob-mass`).
