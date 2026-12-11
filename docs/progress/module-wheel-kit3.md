## UI: the module wheel in kit 3 (2026-12-11, module-wheel-kit3)

- The UI redo's small screens, second PR: `client/screen/ModuleWheelScreen`'s cells now draw in kit 3's thin look (`Kit.thin` with `ModuleWheelScreen.cellLook`, `ThinLook.of(true, active, hovered)`), the same as a thin `KitButton`. Before, each was a kit 2 cell: a dark outline, a steel rim and a plum inside. The active tool's cell is chosen (a deep cyan face in a cyan edge), the one under the mouse is lit (a cyan edge), and the rest have an andesite edge. The face is as solid as `hud.screenOpacityPercent` says, so the world shows through the wheel as through the other kit 3 screens.
- Tests: none new. This is a look change with no layout math; `ThinLook.of` and `Kit.thin` are covered where they were written.
- Client look: in the test client (`vrtest`, w85, a survival mech body), holding the wheel key showed both tool cells in the thin look at GUI scale 2 and 3: the active Mechanical Drill's cell chosen (cyan face and edge), the other see-through with an andesite edge, the world showing through both; under the mouse the other cell's edge lit cyan, and letting go there made it the active tool, its cell then chosen.
- Known issues: none.
- Ref: `module-wheel-kit3`.
