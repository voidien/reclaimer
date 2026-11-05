## The ship layer, part 3: keeping slow ships moving (`ship/motion/ShipKeeper`)
- **Why:** Sable puts a ship slower than about 0.1 blocks or radians a second to sleep after two seconds, and it stops dead: a gently spinning ring or a drifting rock stops. The owner's answer (2026-11-05): every slow ship keeps its speed, asteroid fragments too.
- **Done:**
  - `ShipLayer`, the layer's one subscriber to Sable's post-physics step, runs the precision corrector and then the keeper for each ship, over a copy of Sable's ship list.
  - The keeper gives a ship its speeds back when it goes exactly still after going steadily (speeds changed under 0.1% a step for 60 steps, 1.5 s; Sable waits 2 s) and slowly (under 0.25 blocks or radians a second). A ship that slowed to a stop, was stopped from fast or soon after starting, stays stopped. After a keep its steadiness starts again. Speeds under 0.005 blocks and 0.001 radians a second rest.
  - It also turns and moves the ship by the step Sable lost putting it to sleep, and moves the corrector's true place with it. Sable turns a ship about its centre of mass, so only the drift moves it.
  - `ShipKeeper.letRest(ship, drift, spin)` for code that stops a ship on purpose: the Helm every tick while its holds have nothing to do, and the debug speed and spin commands.
  - `ShipKeepMovingEvent` (`api.event`, cancellable, `setLinear`/`setAngular`): an addon can let a ship rest or change what it gets back. Row in `extension-points.md`.
  - Config `ships.keepMoving`, on by default. The overlay's motion line adds the keeper's state: steady steps, a rest asked, times kept.
- **Fixed, from part 2:** a seated pilot with the dampener on, drifting under the holds' dead band (0.05 blocks a second), drifted on for good. The holds don't push there, and Sable's sleep used to stop the rest, but the corrector's moves keep a drifting ship awake. Inside the dead band on every axis, the Helm now takes the drift off, as far as the ship's working thrusters against it could in a tick (`ThrustAllocator.stoppable`). An axis with no jets, or dry ones, keeps its drift, so a propeller airship's slow start and the wind still move a ship with a seated pilot.
- **Review** (the reviewer agent; the ThinkPad and old PC were offline). Fixed:
  - the snap was a free brake on every axis;
  - the keeper could set a ship going every step against something that stopped it exactly (now steadiness restarts at each keep, with tighter thresholds);
  - the event fired while Sable's list was walked;
  - the spin test couldn't see a wrong turn order (now a tilted, lopsided deck with the corrector off);
  - the event couldn't change speeds.
  Left: the turn hold rests a slow spin on axes the ship has no jets for, as Sable's sleep did before (no regression).
- **Tests:**
  - `ShipKeeperGameTests` (main suite):
    - a 0.05 radian a second spin goes 0.5000 of 0.5000 radians in ten seconds, kept four times; Sable alone stops it at 0.1;
    - a tilted, lopsided deck's kept spin ends 0.00039 radians off the expected turn, its centre of mass unmoved;
    - with the corrector off, near the origin, a 0.08 block a second drift goes 0.7965 of 0.8000 (Sable's own rounding); alone it stops at 0.1593;
    - with both on, a drift goes 1.0000 of 1.0000 and is never put to sleep;
    - a slow drift into a stone wall stops at it (east edge 3902.9996 against 3903.0), never kept;
    - a ship braked to 0.043 a second and then stopped stays stopped;
    - a spin stopped exactly with `letRest` stays stopped;
    - another mod's lock right after a keep, one second into a slow spin, or on a 0.3 radian a second spin: never kept;
    - an addon cancelling the event lets a spin rest (0.1000 radians);
    - an addon halving the spin given back: 0.1946 radians.
  - `AeronauticsGameTests`:
    - `aHelmHoldingItsShipStillLetsItRest`: a seated pilot with the holds on, drifting at 0.03 and turning at 0.03, comes to a dead stop, never kept;
    - `aHelmWithDryThrustersCannotStopADrift`: the same drift with dry thrusters stays 0.03.
  - `ThrustAllocatorTest.aDriftIsTakenOffOnlyAsFarAsTheJetsAgainstItCould`.
- **Faults checked:** each was caught.

  | Fault | Caught by |
  |---|---|
  | keeper off | the spin and the corrector-off drift |
  | no catch-up step | the spin (0.4950) |
  | the catch-up's turn the wrong way round | the tilted spin (0.0026 radians off) |
  | no steadiness rule | the brake (set going again at 0.043) |
  | steadiness not restarted at a keep | the lock (kept 40 times in two seconds) |
  | 20 steady steps, or 0.5 radians a second, as before the review | the two locks |
  | `letRest` ignored | the stop |
  | the event's cancel, or its setter, ignored | the two addon tests |
  | the Helm's snap with no thruster limit | the dry thrusters (0.03 became 0.0) |
  | no Helm snap, or no Helm turn hold | `aHelmHoldingItsShipStillLetsItRest` |
- **Known:**
  - Sable gives no way to ask whether a ship sleeps. The keeper reads "exactly still after 1.5 s steady and slow" as asleep, so our code that stops a ship dead calls `letRest`.
  - The Helm's dead-band snap spends no fuel: at most 0.05 blocks a second's worth.
  - An empty ship has no dampener, so its slow drift goes on. The owner's chosen extra, a Helm switch for dampeners on empty ships, comes later.
  - Asteroid fragments that drift slowly now drift for good (the owner's answer), so they never sleep. A cost and clutter question for the owner.
