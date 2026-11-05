## The ship layer: sweeping fast ships, and 200 blocks a second (`ship/motion/ShipSweeper`)
- **Why:** the owner's choice (2026-11-05): our own sweep of fast ships' paths rather than more Sable steps, since it is cheapest per tick, then the speed limit at 200 with Sable at its default two steps. Sable checks for contacts once a physics step, so a fast ship can pass straight through a thin wall.
- **Done:**
  - `ShipSweeper`, a step of `ShipLayer` before each physics step (`ForgeSablePrePhysicsTickEvent`). A ship whose speed would carry it more than 5/6 of a block in a step is swept along its move against the world's blocks and other ships, each going its own move.
    - The shapes: its own plot's blocks merged into boxes (`ShipShape`), read again each second or when its mass changes. The world's blocks along each box's own path, leaving out Sable's plots, and other ships' blocks from their own plots, merged the same way.
    - The meeting: `ShipSweep`, over the hit boxes' swept test, which now also gives the way in and lets a box stay as deep as it already is.
  - **A meeting partway through a step:** the ship is slowed for that step so it ends it just touching, 0.01 in (or twice Sable's rounding far out). It goes no further along the way in than the other goes, slowed or not. It gets its speed back after the step, once the precision corrector has had it, less any part a contact in the step took off.
  - **A meeting at once** (touching or a little in, and closing where they touch, a point inside both, both ships' spins counted): the closing speed is taken off, shared by mass, never more than they close in a straight line. That is a crash with no bounce.
  - Every fast ship is swept again, up to 8 times a step, while anything changed. A slowing smaller than a millionth doesn't count. No ship is moved, so every ship stays at the same moment of the step. What a ship could meet is gathered once a step at full speed.
  - Config `ships.sweepFastShips` (on), and `ships.speedLimit` now 200. A config file written before keeps the 100 it has; with the sweep on that is safe. With the sweep off, the limit falls back to Sable's steps, as in part 4.
  - The `sablePhysicsSteps` Gradle task writes Sable's default two again; `VR_SABLE_STEPS` picks another number for a bench.
  - `debug shipcost` times Sable alone (its handlers run last before the step and first after) and shows the ship layer's own time.
  - The overlay shows each ship's fast steps and meetings.
  - The fallback mass is `ShipCrash`'s.
- **How it got here:**
  1. **First version.** It put a ship at the wall and left the stop to Sable. A flat deck stopped. A deck tilted 30 degrees met the plate on an edge: Sable slowed it from 200 to 110 and spun it at 51 radians a second, and it carried on through. So the sweep makes the stop itself.
  2. **The review found:**
     - any contact switched the sweep off for that ship;
     - per-block obstacles over the whole path's box cost too much;
     - the shape went stale when blocks broke;
     - a ship brought to a meeting was moved unchecked;
     - the stop's gate used centre speeds;
     - tests: one couldn't fail, two read the config, and crash breaking could hide a pass-through;
     - plots weren't kept apart;
     - two fallback masses.

     All are fixed.
  3. **Moving a ship to its meeting put it later in the step than the ships round it.** A deck pushing another into a plate was moved through the deck it pushed. Now no ship is moved, only slowed.
  4. **The second review found:**
     - the closing speed was measured at the middle of a merged obstacle, maybe twenty blocks off;
     - a ship behind one that was slowed wasn't slowed with it (pushed decks went up to 0.52 into the plate; now 0.02);
     - a ship slowed under the gate wasn't swept again;
     - rounding kept every pass going, each gathering again;
     - the give-back undid what a contact did;
     - tilted ships under the gate weren't measured.

     All are fixed or measured. Left: one allowed depth per box serves every obstacle, as for the hit boxes.
- **Measured, at Sable's two steps, 200 blocks a second, four step positions each** (crash breaking off, a deck above the plate counts as through):

  | Case | Without the sweep | With it |
  |---|---|---|
  | a one-block deck flat into a one-block plate | 3 of 4 through | 0 of 4 |
  | a hollow 5×5×5 hull with one-block walls | | 0 of 4 |
  | a deck tilted 30° | 4 of 4 | 0 of 4 |
  | a deck sliding 0.01 into a wall, towards a fin across it | 4 of 4 | 0 of 4 |
  | two decks head-on, 400 closing | through each other | they meet |
  | a deck pushing another into a plate, four distances | | neither through; the one pushed at most 0.02 in |
  | two decks flush, together at 100 | | 0.000 into the plate and each other |
  | a deck tumbling at 3 radians a second into a plate 48 wide | | stopped short of it, going 1.83 back |

  - A deck ramming an equal still one: both go on at exactly 100.00.
  - The tilted bench: 0 of 4 at every speed from 20 to 200, at two steps (and 50 to 200 at six). Raw it was up to 4 of 4, 2 of 4 at 50, 1 of 4 at 40 (above the gate), and none at 30 or 20 (under it).
- **Cost** (`shipSweepCostBench`, warm):
  - a sweep of a 25-block deck: 6 µs in open space, 30 µs beside a wall;
  - eight decks at 200 beside walls: 0.5 ms a tick;
  - the whole ship layer on the heaviest scene (43 slow ships): 0.08 ms a tick, against Sable's 0.84.
- **Tests** (`ShipSpeedLimitGameTests`), each batch at 200 with crash breaking off and restored after:
  - `aShipAtTheSpeedLimitNeverPassesThroughAThinWall`;
  - `aHollowShipAtTheLimitStopsAtAThinWall`;
  - `aTurnedShipAtTheLimitStopsAtAThinWall`;
  - `aShipSlidingAlongAWallStopsAtAFin`;
  - `twoShipsHeadOnAtTheLimitMeet`;
  - `aShipPushingAnotherIntoAWallStopsWithIt`;
  - `aShipDrivenIntoAWallIsStoppedThere` (0.3 in, and the sweep must have stopped it);
  - `aFastShipRammingAStillOneSharesItsSpeed`;
  - `aTouchingPairStopsTogetherAtAWall`;
  - `aTumblingShipMeetsAWideWallWhereItTouches`;
  - `ShipSweepTest`: the way in, going deeper, sliding, seams, a fin ahead, skips, and where a ship touches a wide wall.
  - The tests watch a deck every tick, so one that goes through and then breaks up counts as through.
- **Faults checked.** Caught:

  | Fault | Caught by |
  |---|---|
  | sweep off | all six wall and ship tests |
  | no stop at a meeting at once | the tilted deck (4 of 4 through) |
  | no allowed depth | the inside test and the slide |
  | the stop not shared by mass | the ram (0 and 0) |
  | other ships' moves ignored | head-on |
  | no speed given back after the step | the ram (20.2 and 20.2) |
  | a ship behind a slowed one judged by full speeds | the push (0.51 into the plate) |
  | the touching point at the obstacle's middle | `ShipSweepTest` (20.0, not 0.0) |
  | the other's move ignored in the maths, the latest meeting taken, no merging | `ShipSweepTest` and `ShipShapeTest` |

  Not caught, and why:
  - **A ship that ends a step 0.02 short of a wall** is still fast, so the next step's sweep catches it. The overlap only saves a step.
  - **One pass instead of eight:** Sable's own contact stops a flat chain once everything starts the step touching. The extra passes matter for a chain meeting on an edge, and no test builds one.
  - **A slowed ship judged fast by its slowed speed:** this matters only when another ship's stop pushes it mid-step, and no test builds that.
  - **The touching point in the tumble GameTest:** there the tumbling corner meets the plate during the slowed step, and Sable's contact with the give-back's rule stops it first. The unit test covers the point.
- **Known:**
  - The sweep follows a ship along its speed, not its spin. A long ship spinning fast has its turn unswept.
  - A ship slowed for a step reaches its meeting up to one step (0.025 s) late.
  - The stop acts at the centre of mass, so it adds no spin, where a real edge hit would.
  - The shape is read again each second or when the ship's mass changes.
  - Beside walls a sweep costs about 30 µs. Keeping the world's boxes from one step to the next would cut it.
  - One allowed depth per ship box serves every obstacle, as for big bodies' hit boxes. A box 0.3 into one thing may go 0.3 into another; the sweep's own 0.01 keeps that small.
  - A collision shape that changes without a change of mass (a door opening on a ship) is seen within a second.
