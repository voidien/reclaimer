area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-17

A joined Video Screen's picture is drawn by its bottom-left screen's block entity, and `VideoScreenRenderer` has no `shouldRenderOffScreen`, so the whole picture ("NO FEED" / "CAMERA n", and PR 5's video) vanishes when that screen's 16-block chunk section is outside the view, even with most of the face in sight: a 6-high screen spanning y 14 to 19, looked at from near its top. Fix: `shouldRenderOffScreen` returns true (not `drawsPicture()`: the global list is fixed when the section compiles). (`cam-screen` review, 2026-12-17)
