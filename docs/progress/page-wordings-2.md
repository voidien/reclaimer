## The mass block's screen says which way it pulls; shorter station lines (2026-11-11)

The owner's second round of answers on the running decisions page.

- **`n1111b-pull-words`: "Show the direction on the screen too."** The Artificial Mass block's screen reads "Gravity 100%, pulling
  down" (`screen.void_reclaimer.artificial_mass.gravity_toward`, shorter than the goggles' line so it fits the 160 px frame), from
  the face the server already sends for the goggles (`ArtificialMassBlockEntity.pullFace`).
- **`n1111b-anchor-line`: "Shorten the others too."** No words were given, so these are mine: "Assembled: 4 of 2000 blocks" (was
  "of up to"), "Not assembled: up to 2000 blocks" (was "Not a station yet: ..."), "Replicator 1.5× within 8 blocks" (was "The
  Replicator works 1.5× as fast within 8 blocks"). The Station Core shares the lines, so its readout is shorter too.

## Decisions pending (for the owner)

- **The shortened words** above are mine; say other words if these read wrong.

## Known issues

- The mass block's screen line was not looked at in the test client: by the font's widths "Gravity 100%, pulling south" is about
  140 px in a 160 px frame. Open the screen in a field and read it.
