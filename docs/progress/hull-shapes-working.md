## 2026-12-22: sloped wired plates, lamps and windows (`hull-shapes-working`)
- A wired plate comes in all seventeen shapes. A hull lamp and a viewport come in the six sloping ones: slope, corner, inner corner, low slope, high slope and upright slope, for a canopy, a raked window or a light in a hull's slant (the owner's answer n1222b-q-shapes).
- The same wheel and the same rules as a plate: one item each, one back, the right-click on a placed one. With a shape picked that a lamp or window lacks, it goes in whole; asked for one on the wheel, it says so and nothing changes.
- Reshaping a placed one keeps what it holds: a wired plate's power and water, a lamp's power, dye and light. Power runs through them as through whole ones, and each weighs and breaks as its whole block.
- A lamp and a window do not come in the thin shapes: a lamp's state also holds its dye and its light, so each shape more is 512 states (n1222k-lamp-window-shapes, on the Running Decisions page).
- `hull/ShapedBlock` has what every shaped block shares, and `hull/PlateFamily` a block with its shapes, so the frames that wear another block's look can use both.
- Tests: `HullShapeGameTests.aLampOrWindowTakesTheShapesItHas`, `aReshapedWireAndLampKeepTheirPower`; turning and mirroring now runs over all of them; `ShapeWheelScreenTest` over the short wheel too.
- 6 of 6 faults caught.
- Not seen in a client yet: the looks at the plates, shapes, wheel, sloped lamp and window and the First Ship are taken together from the top of the stack (`cover-frame`, whose note has them).
- Known issues: none.
