## Performance: body parts are drawn from meshes kept on the graphics card (2026-12-10, body-gpu-default)

- The last step of the owner's Build it on `n1210p-idea-body-gpu-plan`: `body-gpu-parts` built the meshes behind the dev switch `/vrclient bodygpu`, off; it is now on by default (the switch turns it off for an A/B). Two more cases keep the frame's buffer: a glowing body, whose outline is drawn from that buffer (`OutlineBufferSource`), and, as before, a body on a screen, a ghost part, the stand-in box and photo mode's one-pass paints. Photo mode's drawn part scale is now taken from the part's root pose (`BodyRenderer.notePartScale`), as no re-render measures it.
- Numbers: those of `body-gpu-parts` (perf_parked, 7 bodies: ours over the frame about 2.0 to 1.3 ms).
- Tests: `BodyGpuMathTest` from `body-gpu-parts`; nothing new to test outside a client (a switch's default, two fallbacks). No GameTest: client rendering only.

Closes: n1210p-idea-body-gpu-plan

## Decisions pending (for the owner)
- None.

Known issues: none.
Client look: the GPU client, `perf_parked` frozen, each with the switch on, then off: every shell glowing (`/effect give ... glowing`): the same picture to the pixel (the outlines come from the frame's buffer); the player's own body in third person: the same but for its idle sway (the player is not frozen). Not caught in a shot: the hurt flash (the shells cannot be hurt, and the player's flash had passed before the shot); the overlay is written into the mesh by the same `reRender` as before, one mesh for each overlay. Step 1's looks (the parked bodies, the inventory screen's body) stand.
