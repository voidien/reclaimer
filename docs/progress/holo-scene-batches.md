## CC: a Holo Projector's scene costs a few draw calls (2026-12-23, `holo-scene-batches`)

- Known issue `display-holo-4`: a scene's shapes and texts were drawn in the order they were put, and the shared buffers send what they hold at each switch between the two, so 128 labelled boxes cost about 256 draw calls a projector a frame.
- A scene is now drawn in four passes over all its layers, in the world display's order (`client/render/ar/ScenePass`): shapes behind blocks, shapes over them, text behind, text over. Camera feeds come after, as before within a layer.
- Tests: `ScenePassTest.aSceneOfLabelledBoxesIsFourRunsOfOneKind`, seen to fail with `tools/fault.py` (2 of 2 caught: text in the shapes' pass; the last pass left out).
- CLIENT_LINE
- Known issues: none.
