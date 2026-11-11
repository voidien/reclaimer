## Ships: only the speed a body brings pushes the deck it lands on (2026-11-11)

The owner's answer on the running decisions page to the ledge drive: "While a body is in the air the field pulls the deck toward it, so a landing about cancels".

- `Hold.enteredDown`: how fast a body was going down its frame when the hold took it. A mob's is its own speed then; a player's comes from its first claim in the hold, less a tick of pull, held to 1.5 times its body's top flight speed. It is 0 once the body has stood, and for a hold read from a save.
- `Holds.fallAndStep`: the landing's speed (now `ShipPushMath.landingSpeed(fall, pull, entered)`, held to `entered + pull x ticks in the air`) still wakes the ship and is what `bodyLandSpeed` measures; the push is by `enteredDown` alone. So a fall from rest inside the field, a walk off a ledge, a jump or a slime's hop pushes nothing.
- The cancel is taken at the landing, not as a pull each tick: with the 10 blocks a second floor kept (the owner's answer), a pull each tick would make every jump a drive the other way.
- `ShipPush.landed` wakes first and posts `ShipPushedEvent` only when something pushes; a cancelled event no longer stops the wake. `Hold.powered` (d2a02eb0) is gone: nothing a body does after it first stands pushes.
- Tests: `HeldPlayerGameTests.aHardLandingWakesAndPushesTheDeckAndAJumpDoesNot` (a fall from rest pushes nothing; one begun at 10 blocks a second pushes) and `aMobsHardLandingPushesTheDeckByItsSize` (the same for a cow); fault-checked both ways (no push at all; the whole speed pushes). Unit: `ShipPushMathTest` for the entry speed.
- The fifth code merge since the full CI: it runs next, here (the idle machine, by the owner's rule of today).

### Known issues
- A body that falls a long way inside one ship's field (a tall hangar) wakes the ship and pushes nothing, by the owner's answer. A hard landing that pushes now needs a body that arrives at speed: it flies in with thrusters off, or falls in from another frame.
- From the review, left for now: a hold made again in mid-air on the same ship counts the speed gained under its first field as brought in. Two fields with a gap between them on one ship (fall out of the upper, into the lower), or a deck field beside a wall field, are a ledge drive again. The fix: remember a release from a ship with no stand since, and carry `enteredDown` across to a hold on the same ship a few ticks later.
- The reviewer ran once; fixed from it: a player's first claim brings no more speed than the claim itself moved it down, the event's docs, and the bunched-claims case of the test (it could no longer fail). Left: a body that comes in faster than drag allows is counted at the speed it came with.
- No test that the wake alone happens for a fall from rest.

## Ideas for the owner
- **Landing facts in the hold readout** (the reviewer's): the speed brought in, the ticks in the air and the last landing (speed, the part that pushed, woke or not) in `debug hold`. Drives through a gap or a face change would show at once.
- **A GameTest for the gap drive** (the reviewer's): two stacked fields on one deck with a gap; a cow walks off the upper ledge again and again and the deck must not gain speed.

## Decisions pending (for the owner)
- **Should a landing that only wakes the ship post an event? (2026-11-11)** Default taken alone: no; `ShipPushedEvent` is posted only when something pushes. The other way: post it with a zero push and the full landing speed, so an addon can react to any deck impact (a thud, deck damage).
- **Two fields with a gap on one ship still make a ledge drive (2026-11-11).** Default taken alone: left as it is, since it needs a ship built for it. The fix is known (carry the speed brought in across a new hold on the same ship).
