## UI: the boot lights the clusters (2026-12-11, boot-lights-clusters)

- The UI redo's "boot lighting the cluster" (docs/design/ui.md, "Systems online"; the 12-02 audit's step 16 and its map row "Systems online boot": "The boot now visibly turns on the new cluster"). While the systems online boot plays, a 1 px cyan edge lights round the top and sides of the body's cluster (bottom left) and the vessel's (bottom right) as the scan line reaches each plate's top, stays lit while the line runs on, then fades with "SYSTEMS ONLINE" (`SystemsBoot.clusterLight`, drawn by `BootLayer`). With flashing reduced there is no line, so the edges only fade in and out with the words. A cluster that shows nothing gets no edge.
- Not in this PR: the size-class frame's part of the boot (the frames are not built: row n1211k-q-size-class-frames).
- Tests (faults 3 of 3 caught: always lit, always lit after the sweep, lit from the wrong side): `SystemsBootTest.theClustersLightAsTheScanLineReachesThem` (every tick of the boot, flashing on and off).
- Client look: seated at the scene ship's Helm, GUI scale 2, `systems forget @s void_reclaimer:mech` to replay the boot, a burst of shots: with the scan line past the body's cluster its plate has a cyan edge on its top and sides, while the vessel's cluster, lower down, waits unlit for the line; the rest of the boot as before.
- Known issues: none.

## Decisions pending (for the owner)
- n1211q-da-boot-lights-clusters: during the systems online boot, each HUD cluster gets a 1 px cyan edge as the scan line reaches it, fading with the words; with flashing reduced, a fade only. (Decided alone: screen look.)
