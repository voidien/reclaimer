## UI: the dust bars get a rim (2026-12-11, meter-rim)

- The UI audit's dust meter ("bars 3 px with a 1 px track rim so dark kinds such as Carbon show"): each kind's bar is now 3 px inside a 1 px rim in `Kit.RIM`, in the same 5 px box under the row's text where the 4 px bar was, so the width the meter takes is unchanged; an empty bar or a dark kind's fill shows its length on the plate. The body's inventory draws the same rows and gets the rim too. `DustMeterLayer.BAR_TOP`, `BAR_BOX`, `filled`.
- Tests: `DustMeterLayerTest.aBarIsThreePixelsInsideARimThatFitsTheRow`, `aFullBarFillsInsideItsRimAndNoFurther`; faults 2 of 2 caught.
- Client look: 2026-12-11, test client, full HUD (enlarged crop): each bar a 3 px track inside a blue-grey 1 px rim; the empty bars show their full length as a rim; Carbon's dark grey-violet fill at 600 runs the whole length inside its rim and reads as a full bar on the plate.

## Decisions pending (for the owner)
- n1211zc-da-meter-rim: the dust meter's bars are 3 px inside a 1 px rim (the kit's rim colour), on the HUD and in the body's inventory, as the UI audit proposed. (Decided alone: screen layout.)
