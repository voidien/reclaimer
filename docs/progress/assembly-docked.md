## Modular body PR 3e: the Assembly view marks a docked body (2026-11-20)

Build order step 8, the modular body (the Modular Body page, rows `n1119k-body-*`: "The docked Drone is hidden, with a marker at the core mount in the Assembly view"). PR 3's last step, client only.

- While a body is docked in the frame, the Assembly view shows the frame's core mounts at once, without the socket chosen first, each with a steady green ring round its marker (`Kit.OK`, the colour of what works); hovering one adds a line under its name: "Drone docked here: its core runs this frame" (the docked body's size class by name). The docked body itself is not drawn. `AssemblyMarkers.visible(..., docked)` and `coreMount`, `AssemblyScreen.renderMarkers` and `dockedSize`; lang `assembly.void_reclaimer.docked`.
- Tests: `AssemblyMarkersTest.aDockedBodyShowsTheFramesCoreMountWithoutItsSocketChosen`.
- Docs: `docs/design/body.md` ("Assembly view", and the plan: PR 3e built, the modular body done).

Seen to fail (`tools/fault.py`): with the docked rule taken out of `visible`, and with `coreMount` asking for a tool mount instead, the test fails both times.

Client look (2026-11-20, the arena: a preset Drone with a Mk III core docked by Y into a Mech from `link spawn mech`, then `/vrphoto screen assembly`): with no socket chosen, the torso's core mount shows at once, a gold marker inside an 11-pixel green ring, the other mounts still waiting for their sockets. Hovering it: "Torso / Core", then in green "Drone docked here: its core runs this frame". The right panel reads the two together: Mech, mass 7.5 of 5, core tier 3, "Too heavy: slower, hungrier". This screen draws at GUI scale 2 (640 x 360), so `quick.sh ghover`, which counts scale 3, missed the marker; `xt.py hover` at the real pixel found it.

## Ideas for the owner
- (n1120k-dock-mass-budget) **A docked Drone puts a preset Mech over its mass budget, so every dock reads "Too heavy: slower, hungrier"** (seen in the client look): the Mech alone is about 4.6 of its 5, and the docked Drone is carried as mass (PR 2a), 2.1 more (2.9 with a Mk III core), so the two read 7.5 of 5. The dock's own core is what runs the frame, so the frame's empty core mount could take the docked body's mass off the budget (counting only what it exceeds a core module's), or the Mech's budget could allow for one docked Drone. Left as built until the owner says.
