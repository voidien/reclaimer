## 2026-12-23: a hologram shows the model's own paint (`holo-wash`)
- The owner's Build it (`n1223e-idea-holo-wash`): the blue wash of a model, a body or a part on a Holo Projector now lies under its paint, and only on the faces turned to the viewer (`HoloRenderTypes.WASH`). Before, it was drawn last; with ImmediatelyFast, which draws one render type in one go, it covered the first hologram in sight and lay under all the others.
- It writes no depth, so a hologram still never hides glass or particles behind it.
