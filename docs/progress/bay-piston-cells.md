## 2026-12-24: a Repair Bay knows the load of a piston that was out as it started (`bay-piston-cells`)
- **Fixed:** a damaged ship held at a Repair Bay in the very moment a piston aboard pulled its load in had that load marked as missing, a block off from where it was, and a repair built a second one. A piston taken up partly out names its blocks as if it were in; the bay now reads them as the Docking Clamp does (`MovingParts.takenFrom`).
- Still open in `bay-copy-contraption-cells`: a piston or gantry that stands elsewhere than at the last clean hold.
- Tests: `BayCopyGameTests.whatAPistonTakenUpOutMovesIsNeitherLostNorForgotten`.
- Not seen in a client: nothing new to look at.
