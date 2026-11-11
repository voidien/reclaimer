## A hard landing wakes and pushes the ship (2026-11-11)

The last but two of the ship layer's extras; the owner's answer on the running decisions page: "Wake it, and a landing pushes the ship by the body's mass and speed".

- A held player's body that lands on a ship's deck after a fall wakes the ship (`PhysicsPipeline.wakeUp`, from `javap`) and pushes it the way the body fell (`ShipPush.landed`, called from `Holds.fallAndStep` on the server). The speed is the fall's, worked out from the distance the server swept (`ShipPushMath.landingSpeed`); the push uses the flying body's numbers and posts `ShipPushedEvent`.
- Config `bodyLandSpeed` (10 blocks a second; 0 switches it off): a slower landing pushes nothing, so a jump on a deck, which lands at about 9, is no drive.
- Tests: GameTest `HeldPlayerGameTests.aHardLandingWakesAndPushesTheDeckAndAJumpDoesNot` (a 5 x 5 deck asleep for three seconds: 2.9 b/s after a 10-block landing, nothing after a 1-block one); unit `ShipPushMathTest.aLandingIsAsFastAsItsFallAndNoFasterThanDragAllows`. Fault-checked twice: without the slowest-landing rule "a jump's landing pushed the deck ... 0.6375 b/s"; with the fall's speed zeroed "a hard landing did not push the deck".
- The reviewer agent (once) found four things, all fixed here: a landing on world rock beside the ship pushed the ship (now only the ship's own blocks under the feet count, `Holds.onDeck`); a client could claim a path that built a fall with no time to fall (the speed is held to the pull times the ticks off the ground, `Hold.airSince`; the test's third case, fault-checked: "a fall with no time to fall pushed the deck"); a deadly landing pushed nothing (the push now comes before the damage); an addon could not tell a landing from a hit (`ShipPushedEvent.isLanding()`).
- Known, from the review, not fixed: climbing gives the ship nothing back, so walking off a ledge of two blocks or more, over and over, drives a ship along its down. And a body that flies into a field fast and lands from half a block pushes nothing. The world-rock case and the push-before-damage order have no test of their own.
- Known: the test cannot tell the wake from the push, since Sable cannot be asked whether a ship sleeps. Not looked at in the client.

## Ideas for the owner

- From the reviewer agent (2026-11-11): a `debug landing` readout (each push's fall, speed, surface, impulse and the deck's speed change); the air ticks beside the fall in `HoldReadout`; a GameTest that adds up what a held player pushes into a deck over a climb-and-drop loop, which should come to about nothing.

## Decisions pending (for the owner)

- **Walking off a ledge drives the ship.** Default: left as built, since you asked for the push. Alternative: while a body is in the air the field pulls the deck toward it by the body's mass, so a landing about cancels and only a fall from outside the ship's own field pushes.

- **The slowest landing that pushes: 10 blocks a second.** Default taken so a jump (about 9) pushes nothing; otherwise jumping on a deck would drive the ship one way. Alternative: every landing pushes and the jump pushes back the other way when it leaves the deck.
- **Players' bodies only.** Mobs and items that land push nothing: they have no mass of ours. Alternative: give them a mass by their size.
