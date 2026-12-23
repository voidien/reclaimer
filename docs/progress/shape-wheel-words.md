## 2026-12-23: the shape wheel's words read well and say what letting go does (`shape-wheel-words`)
- The hint in the middle broke as "Right-click: reshape what I aim" over a lone "at", straight on the hull behind it. Its lines are now about as long as each other, each on a dark plate like the shape's name (`ShapeWheelScreen.evenWidth`).
- While a shape is pointed at, the wheel says "Let go: place it like this", which nothing on it said before. Not after a right-click on a placed plate, since letting go then picks nothing.
- Client only. Row `n1223e-da-shape-wheel-words`.
- Tests: `ShapeWheelScreenTest.noWordIsLeftAloneOnTheLastLine`.
- Seen to fail: 1 of 1 fault.
