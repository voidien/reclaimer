## Debug tools: `/vrclient camera`, the camera's distance and what pulled it in (2026-12-13, debug-camera)
The owner's Build it on `n1213a-idea-debug-camera` (it would have found the Helm camera's cause in one line rather than from probe positions).
- `client/debug/CameraProbe`: the body's camera-distance hook (`BodyRenderEvents`) notes the last frame's distances (the body's own, the chosen one, the orbit zoom); `/vrclient camera` prints the wanted distance, the distance the camera stands from the eyes, and the nearest block vanilla's eight pull-in rays meet (corners 0.1 off the eyes, the visual shape, the pilot's own ship passed as `HelmCamera.passOwnShip` passes it): its id, place, and the ship's name or "a world block"; at a Helm, a line naming the ship the rays pass through. First person and no frame yet say so. Read only, client only.
- Tests: `CameraProbeTest` (the lines: a ship's block, a world block, no pull at the wanted distance, first person, no frame). Faults: see the PR.
- Not seen in a client: a debug readout; looked at with the stretch's batch look if time allows.

## Decisions pending (for the owner)
- None (built on the owner's Build it; read-only).
