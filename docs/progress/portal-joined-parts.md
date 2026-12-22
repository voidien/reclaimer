## 2026-12-21: A ship with another hull joined on is turned back by the portal whole (`portal-joined-parts`)
- What a swivel bearing turns is a hull of its own in Sable, and so is whatever a rope, a spring or a docking connector ties on. The Atmospheric Portal took across only the ship's own blocks: the other hull stayed behind for good, and the bearing came through turning nothing.
- The portal now asks Sable's chain of joined hulls, and turns such a ship back with a line of its own: "Let go of what a swivel bearing, rope, spring or docking connector joins to the vessel before it can cross." Nothing is taken apart. Our own clamps, tugs and bays were already checked (`Jumps.joined`).
- A jump still moves such a ship and leaves the joined hull where it was: known issue `jump-leaves-joined-hulls`. Super glue is still lost in a crossing, and what hangs or stands on the ship stays behind: known issue `portal-loses-hung-entities`. Both found by reading Sable's and our code, not yet reproduced in a test.
- Tests: `ShipPortalGameTests.aShipWithASwivelBearingsPartOnItIsTurnedBackWhole` (a real swivel bearing with its part turned; both hulls still here, nothing arrived). Faults: `faults/portal-joined-parts.txt`, with the ship.

## Decisions pending (for the owner)
- (n1221j-da-portal-joined-parts) The Atmospheric Portal turns back a ship that a swivel bearing, rope, spring or docking connector joins to another hull, rather than crossing without that hull. Default taken: turn it back.
- Client look: the new line, put on the action bar by command, fits on one line at 1280 x 720 (2026-12-21). The turned-back ship itself was not watched in a client; the GameTest does it.
