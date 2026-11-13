## i036: a known limit of the readout pin (2026-11-13)
- Found reading the merged diff again: a Create contraption that turns a pinned Holo Projector and its block keeps the pin's offset unturned, so after a quarter turn the readout reads another block (or nothing). A Sable vessel is not affected: its plot turns as a whole. Written into `docs/design/plans.md` beside the pin; not fixed.

## Ideas for the owner
- **Turn a pin with its contraption** (i036, 2026-11-13): implementing Create's `TransformableBlockEntity` on the Holo Projector would turn the pin's offset with a contraption's rotation (and mirror), so a pinned readout on a bearing or a gantry keeps its block. Small, but it needs a contraption GameTest.
