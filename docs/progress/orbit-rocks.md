## Black holes: the Orbital Computer round giant rocks (2026-12-11, orbit-rocks)

- The Orbital Computer, PR (7) (docs/design/plans.md, "The Orbital Computer"; the owner's answer `n1211b-orb-around`, "round black holes and giant rocks"): away from a black hole's reach, `ClientOrbit` reads the body's orbit round the big rock whose natural gravity holds it (`space/NaturalFields.at`, the field with the nearest middle, `ClientOrbit.nearestRock`): its constant pull, in blocks a second squared, from the field; the rock's size from the field's radius over its reach (`naturalGravity` reach, 1.5 times the rock's size by default); `OrbitPlot.readout(Rock, ...)` and `OrbitPlot.path(Rock, ...)`'s step run. The panel, the dotted path and the burn mark show for it as for a hole; the passes and the warning say "THE ROCK" ("PASSES 12 TO 40 b OFF THE ROCK, LAP 95 s", red "PATH MEETS THE ROCK"), and never a point of no return, which a rock's constant pull no thrust is weaker than has none to give.
- Only natural gravity: a Gravity Generator's point field is not read as a rock (it has no rock of a known size to pass over).
- Tests: `OrbitalComputerLinesTest` (the rock's words; the nearest point field, its size, reach and pull), `HudShortFormsTest` (the rock warning's short form).
- Seen to fail (`tools/fault.py`, 6 of 6): the rock read from a plane field too (the plane middle), the farthest field taken, the rock its whole field, its pull a twentieth, the passes and the warning saying the edge round a rock.
- CLIENT_LOOK
- Known issues: a rock so big its field reaches the 256-block cap is read as smaller than it is, so its passes read high by the difference.
- Ref: `orbit-rocks`.

## Decisions pending (for the owner)
- n1211w-da-orbit-rocks-which: round rocks the computer reads only big rocks' natural gravity, the field with the nearest middle, not a Gravity Generator's point field, and only away from a black hole's reach (a hole first). (Decided alone: what the readout shows, no gameplay effect.)
- n1211w-da-orbit-rocks-words: round a rock the rows say "OFF THE ROCK" and "PATH MEETS THE ROCK" (short "ROCK HIT") in place of the edge. (Decided alone: wording.)
