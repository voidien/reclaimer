## Debug: camcheck board-leave (2026-12-13, `camcheck-board-leave`)
A camcheck case for getting on and off a deck: held on `scene ship`'s deck, the deck rolled by `debug shipspin` and stopped, then let go adrift (`debug hold @s release`) and held again (`debug hold @s`). The held frames get the usual check until the let-go; from then on every frame, held or not, goes through a new frame-to-frame check, `CamCheckMath.Jumps`: no frame may turn more than the camera's roll ease allows (180°/s, plus 1.0°), and the camera's place off the feet may move only as the view turns it (0.05 b). Every frame is still written to the CSV. It also covers the task's `parked-letgo` (L46): run as a Titan, the same case lets a parked big body go.

- Tests: unit test `CamCheckMathTest.aLetGoMayEaseTheRollButNotJumpIt`. Seen to fail: `tools/fault.py`, the turn measured without the frame's time and the move set to nothing (faults-board-leave.txt in the camera folder below).
- Client look: in the test client, as a Drone the held part passes and the let-go warns: a jump off the feet of 1.3 to 1.9 b in the let-go's frame; as a Titan, 24 b (~/Projects/reclaimer-audit/solo-1213b/camera/run3-w233.txt, run4-w233.txt). The cause is the eyes: along the frame's up when held, the world's when adrift, and this deck is upside down by then. Logged as the new known issue `let-go-eye-jump`, not fixed here.
- Left: the eye jump (known issue `let-go-eye-jump`); held again, a parked big body is laid flat on its face at once, which is by design.

## Decisions pending (for the owner)
- None.
