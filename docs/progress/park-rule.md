## Held bodies 6.1b, part two: X parks a Shuttle where it fits (2026-11-11)
- **X switches any body's thrusters off** (the owner's briefing answer of 2026-11-11). `ThrusterFlight.hasSwitch` is true for every body; what legs or a Mag Boots module give is boots (`ThrusterFlight.hasBoots`), and `Holds.bootsOn` asks that. A body without legs reads "Thrusters: OFF. You drift, and gravity sets you down." and the key is named "Toggle Thrusters".
- **The park rule** (`Holds.decide`, `parkLift`, `flat`, `hasBoxes`): a body with hit boxes whose thrusters are off, or that has no thrust, is parked (`Holds.holdParked`'s kind of hold) in a ship's plane field when its size class says `parks_aboard` and it fits whole: clear of the ship's blocks and the world's and inside the field, where it is or up to half a block higher. It falls to the deck and rides; X again lets it go and it flies. The fit is asked only at the take.
- **`parks_aboard`** is a new optional field of `void_reclaimer:size_class` (false by default; true for the Shuttle), so the Frigate and the Titan are a data line each when their turn comes.
- Tests: `HeldPlayerGameTests.aSwitchedOffShuttleParksWhereItFits` (not held flying, not among posts, parked where it fits, resting, let go switched on, a Ship never held), `FlightGameTests.aMechAndADroneSwitchTheirThrustersOff`, `MagBootsGameTests` (a bare Drone switches off and has no boots). Faults caught: `parks_aboard` false in the Shuttle's JSON, `fits` given no blocks, `hasSwitch` back to legs only.
- Extension rule 7: `parks_aboard` is covered by the built-in Shuttle (true) and Ship (false) in the rule's GameTest; the test pack has no size class of its own with it.

## Known issues: the park rule (2026-11-11)
- The drawn body and `BoxCollision.boxes` keep the world heading the body was taken with: on a ship that turns, a parked Shuttle is drawn (and hits flying things) where it pointed, not where it stands. The next PR makes the heading follow the frame.
- No GameTest covers a body at a field's edge (`parkLift`'s "inside the frame's plane fields" check); the unit test of `BigBoxes.fits` does.
- Not looked at in a client yet.

## Decisions pending (for the owner)
- **A switched-off Drone in a field** walks in the frame as a thrustless Drone does (it is held as one box and falls to the deck); only bodies with hit boxes park. Other choice: a switched-off small body without legs just drifts through fields.
- **A big body is only ever parked.** A thrustless Ship or Titan was held as one box before; now it is not held at all until its class parks (`parks_aboard`), and Mag Boots or a spinning ship never hold a big body. Other choice: keep the one-box hold for classes that do not park yet.
- **A Shuttle hovering low is lifted to fit:** it is taken from up to 0.5 blocks higher than it hangs if that clears the deck (`PARK_LIFTS`). Other choice: it must fit exactly where it is, which means switching off only from clear above the deck.

## Ideas for the owner
- **An event as a gravity field is built**, so an addon can change or cancel one (a zone that switches gravity off, a suit that ignores weak fields). Nothing fires there today.
