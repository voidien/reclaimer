## `debug clamp` says how far off the nearest vessel is when a clamp finds no visitor (2026-11-23, `clamp-no-visitor-why`)
Built from the owner's answer of 2026-11-23 on the Running page: idea `t1122b-clamp-no-visitor-why`, "Build it (recommended)".

The ring scene's docking (`scene-spin-ring`) took three runs and two added log lines to show that a vessel stood 0.7 of a block high, because a Docking Clamp answers `NO_VISITOR` and nothing more. `debug clamp` now says it.

- **The line.** For a clamp whose last answer is "no visitor in front of it", `ClampsReadout.lines` looks, as it stands now, for the nearest block of any other vessel (`StationAssembly.blocksOf`, every ship whose centre is within 256 blocks of the clamp's face) and says where it lies from the cell in front of the clamp, in the clamp's own ship's axes (east, up and south are plus), largest first, with the distance: `... empty (no visitor in front of it: the nearest vessel, "Visitor", has a block 0.7 above and 0.2 east of the cell in front of the clamp, 0.7 blocks off)`. A block under 0.05 away on an axis is not named; a vessel more than 8 blocks off only has its distance said (`the nearest vessel, "Far", is 41.3 blocks off`); an unnamed one is "an unnamed vessel"; with no other vessel loaded it says "no other vessel is loaded". A clamp with any other answer, and a clamp on no ship, say what they said before. `ClampsReadout.Row` gains a `why` (null when there is nothing to add).
- **Tests.** `ClampsReadoutTest` gains 5: the offset in words (above, east; a single offset reads "0.7 above the cell", a compass one "2 south of the cell"), the order and the three-axis list, the 8-block limit, an unnamed vessel and none, and a reason added only where one is given. `StationGameTests.aClampWithNoVisitorSaysHowFarOffTheNearestVesselIs` (aero suite) builds a Station Core, a stone and a clamp facing south, and a three-stone bar two cells clear of its face: the clamp's line in `debug clamp` reads "has a block 2 south of the cell in front of the clamp"; the bar then lifted a block and a third, the line reads "1.3 above and 1 south". Its own spot (116,200, 3,000).
- **Docs.** `docs/debug-commands.md`'s `debug clamp` row says it.

Seen to fail (`tools/fault.py`, 2026-11-23): 6 of 6 caught, the GameTest baseline green first.
- The 8-block limit made never true: `aVesselFarOffOnlyHasItsDistanceSaid` fails (a vessel 50 blocks off gets "40 south and 30 east").
- The clamp's own station counted as a vessel (`ship == station` dropped): the GameTest fails, "two cells off, the clamp's line reads: WhyNone: clamp at ...".
- East and west swapped: `aClampThatFoundNoVisitorSaysHowFarOffTheNearestVesselIs` and `theOffsetIsSaidLargestFirstWithAWordForEachDirection` fail.
- The reason never looked for (`false ? whyNoVisitor(...)`): the GameTest fails, its line has no reason.
- Largest first not kept (no `.reversed()`): both offset tests fail.
- Above and below swapped: the GameTest fails ("lifted, the clamp's line reads ...").
Not tested: a clamp on a station that is itself turned (the offset is rotated into the station's axes by its orientation; the GameTest's station is level).

Not seen in a client: the line is plain text from `debug clamp`, read by the GameTest as the command builds it; not typed into a running game.

- Closes: t1122b-clamp-no-visitor-why
