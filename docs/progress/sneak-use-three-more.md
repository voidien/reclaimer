## The Dust Tank, the Asteroid Tug and the Blueprint Printer answer a flying body's sneaking use (2026-11-26, `sneak-use-three-more`)
Found after the belt fix (`sneak-set-against-belt`), by reading every place the server asks the sneak flag: three more blocks have an empty-hand sneaking use that the morning's tag (`#void_reclaimer:sneak_use`, the owner's answer n1126b-sneak-use-in-flight, "Tagged blocks") did not list. Built alone, as the same fault in what the owner answered; row n1126e-sneak-use-three-more asks to keep or undo it.

- Seen in the replay's save copy with real keys before the change: a plain click on a Dust Tank stored all the Mech's dust (14 Metallic, 24 Silicate, 14 Ice, 26 Carbon), and no Shift-click gave it back, flying or with the thrusters off: the client gave the click to the active tool (`ClientNaniteController.onUseKey`). Only `debug use ... sneak` took it back. A player loses the dust until the tank is broken.
- The change is data: `ModBlockTagsProvider` adds the Dust Tank (sneaking use: its dust back), the Asteroid Tug (sneaking use: grab or let go) and the Blueprint Printer (sneaking use: the schematic out) to the tag. `ClientNaniteController` and `flight/FlightSneakUse` already go by the tag.
- `DustTankGameTests.aFlyingBodyHoldingThrustDownTakesItsDustBack`; `docs/design/extension-points.md` lists the three.
- Seen to fail (`tools/fault.py`, 2 of 2 caught): the tank taken out of the generated tag ("Dust Tank is not in #void_reclaimer:sneak_use"); `FlightSneakUse` not setting the sneak ("took no dust back: the tank holds 10.0 of 10.0").
- Client look, real keys, flying, in a copy of the replay's save (deleted after): a plain click stored the four kinds; Shift held 0.3 s and a right-click emptied the tank again. Clip: `sneak-use-dust-tank.mp4` in the replay's clips folder. The Tug and the Printer were not looked at in the client: they go by the same tag and the same call.
- Known issue: the sneaking uses that are not an empty hand on a block (a Helper Drone taken back, the drone item's sneaking uses, a shell scrapped, a Body Blueprint saved over) are still out of a flying body's reach, by the code; not seen in the client. Line in `docs/known-issues.md`.

## Ideas for the owner
- (n1126e-sneak-key-in-flight) **One rule for the sneak in flight.** Each fix so far names its case (a block in hand, a tagged block). The cases left (an entity, an item's own sneaking use) could all go by one rule: the server takes "thrust down held" for the sneak on any use. It would make every sneaking use work in flight at once, at the price that a player sinking past a machine with Shift held gets the sneaking use where today it gets the plain one.

## Decisions pending (for the owner)
- (n1126e-sneak-use-three-more) Three blocks were added to the sneak-use tag without your answer (Dust Tank, Asteroid Tug, Blueprint Printer). Keep, or undo?
