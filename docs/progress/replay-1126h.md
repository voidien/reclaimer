## replay-1126h: the second payload batch launched, a Helper Drone gathers dust, and the one-way crawl again (2026-11-26)

The replay in `vrfirst6`, the stretch of 2026-11-26 from 16:03 (the log is `run/p19-notes.md` in the client worktree; clips in the replay's clips folder).

- **A second batch of two payloads, every part made in play** (cells, sheets, graphite, Carbon Composite Plates, Liquid Silicon), loaded by hand into the payload line's eight Deployers and two Spouts; the line made both with no hand on it in under three minutes. Launches 5 to 7 (clips `payload-line-second-batch`, `pad-reassembled-two-launches`).
- **Finding 74, corrected:** a Solar Tracker under a lone block at any height gave 90% (230.4 SU) and Crushing Wheels that ask 256 stood still, saying nothing. The block was the launch pad's own ring, ten blocks over the crusher, not a stray Scaffold. Fixed by `tracker-shade-near` (the owner's answer on `n1126f-shaded-tracker-says-nothing`).
- **Finding 75:** a Depot mined with a Shaft in the selected hand dropped nothing (the T14's `lost-depot`; row `t1126e-busy-hand-loss`, open).
- **Finding 76:** I mined a ring block of the pad, taking it for a stray; the pad set itself down with no word and the line went on filling a controller that would not fire. A second ring cell was air too. Fixed by `pad-says-ring` (the owner's answer on `n1126g-pad-down-says-nothing`).
- **A Helper Drone from dust alone** (60 Metallic, 40 Silicate, 10 Ice, 40 Carbon, 90 s), its collect point set and the drone released and taken back with real keys in flight, each first try (the fix of `drone-sneak-in-flight`, in play). It gathered 3.2 Metallic a minute at 50% density; the Mech at rest beside it 4.8, the Mech flying passes 9. Its tank of 50 took 16 minutes; it then flew to the Mech and gave what fitted (clips `drone-collects-dust`, `drone-hands-over-dust`). It works only while its owner is within 96 blocks (`helper.ownerRange`).
- **The dust store is per kind** (200 each for this Mech), not 222 in all as the log of 13:14 said: Metallic stopped at exactly 200.0.
- **What a payload costs:** about 70 minutes of hand work at the machines each, and about 8 Metallic, 8 Silicate, 4 Ice, 24 Carbon and 4 Metallic rock. Dense Swarm asks 51; launches stand at 7. Row `n1126h-payload-costs-an-hour`.
- **Finding 69 again, 20 minutes, with numbers:** see the known issue below.

Known issues:
- Thrust toward one side of the world crawled (0.4 b/s) and thrust the other way went at double speed, whichever key gave it, for the last 20 minutes of the sitting; across that line and up and down it was normal, and at rest the Mech stayed put. `debug flight`: W heard, powered, 2.44 b/s2 to push, "Moving at 0.0 b/s". In the Metallic cloud the favoured way was north-east, 200 blocks higher it was west. It began in the minute a Helper Drone handed over its dust and a solar flare began; it went on with the drone taken back and the weather calm. No tether, no black hole, no vessel within 64 blocks, no screen open, 0 pull-backs. Not tried: a `/tp` (which ended the morning's crawl), the dampener off, leaving the world. Not explained. From the code, a guess: `ThrusterFlight.step` works in the frame of `ShipFrame.speed`, and `ShipFrame.aboard` takes Sable's tracking sub-level with no check of distance.
- A collecting Helper Drone whose owner's store is full of its dust cannot give, waits, and follows the owner for good (290 blocks from its collect point here, inside the Mech's own place); nothing says a drone is waiting.
- Taking a Helper Drone back destroys the dust in its tank (`HelperDrone.interact` makes the item and discards the drone); nothing says so.

## Ideas for the owner
- (n1126h-debug-flight-frame) **`debug flight` could print the ship frame.** One more line: the ship whose frame the body flies in, its speed where the body is, and Sable's carried speed. The crawl of finding 69 would then name its cause the next time. Row `n1126h-thrust-one-way-crawl`.
- (n1126h-drone-waits-at-its-point) **A drone that cannot give could wait at its collect point and say why once.** Row `n1126h-drone-follows-full-owner`.
- (n1126h-drone-keeps-its-tank) **A drone taken back could give what fits and keep the rest in its item.** Row `n1126h-drone-take-back-loses-tank`.
