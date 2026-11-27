## frame-range-tracked: a ship Sable still counts a body as on is its flight frame only within range (2026-11-26)

Replay finding 69, the one-way crawl (row `n1126h-thrust-one-way-crawl`), most likely explained and fixed. What was found, after `debug-flight-frame` gave the lines to read:

- `ShipFrame.tick` drops a ship the body left once it is farther than `flight.shipFrameRange` (48), but skipped that check for the ship `ShipFrame.aboard` returned, and `aboard` ends with Sable's own answer to "which ship is this body on". At a Helm in the `ship` scene the client's Sable already names a ship where the server's names none, so that answer is client state; a `/tp` and a rejoin both clear it, and both ended the crawl.
- A frame's speed is the ship's speed where the body is (`ShipMotion.speedAt`), spin included. A rock turning once a minute (the most a drifting rock is given) is a frame going 6 b/s sixty blocks away, across the line to the rock: thrust against it crawls, with it doubles, and the favoured way turns as the body moves round the rock. That is what was measured (top speed 7.4: 0.3 to 0.6 b/s one way, 4.5 to 6 the other; north-east in the cloud, west 200 blocks up).
- The save has such rocks: `/sable storage find_all_sub_levels` lists six small vessels of Metallic rock and a `rock_fragment`.

The change: `aboard` takes Sable's ship only within the range of its box (`ShipFrame.trackedBy`, a field so a test can say what Sable would). A held body and a Helm's seat are as before.

- Test: `AeronauticsGameTests.aShipSableStillCountsABodyAsOnIsItsFrameOnlyWithinRange`; one fault caught (the range taken out: "a ship 88.0 blocks off is still the body's frame").

Known issues: not seen fixed in play: the crawl cannot be brought on at will. Within the range a rock that brushed the body is still its frame until the body is 48 blocks off.

## Ideas for the owner
- (n1126i-far-rocks-pile-up) **Small vessels of rock sit 20,000 to 59,000 blocks straight above the replay's rig.** Six in `vrfirst6` (`/sable storage find_all_sub_levels`: four at y 20,189 to 30,977, a `rock_fragment` at y 59,318), each a few blocks of Metallic rock, asleep, never removed. How they went straight up is not known (their x and z are within 200 blocks of the rig). A rule that puts away or removes a small rock vessel past some distance from every player would stop the pile growing; worth a look before more hours of play.
- (n1126i-brushed-rock-frame) **A rock that brushes the body could be no frame at all.** The class says "a ship merely passing never counts", but Sable counts a brush as being on it. Only a ship the body stands on, sits in or is held by need be a frame.
