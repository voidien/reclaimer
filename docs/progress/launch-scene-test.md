## A test left a launcher firing
- `theSignalFadesTowardsTheEdge` failed the moment new tests moved it to the batch after `theLaunchSceneIsAssembledAndLoadedEvenBuiltTwice`. That test built the launch scene, which fires since it runs at 64 RPM, and left it running, so satellites went on reaching the sphere every test shares. The signal test read a seat's range at tier 1, then the next launch test reset the sphere, and the player stood out of range.
- The scene test now takes its complex down. The signal test's message prints the link, both ranges and the position, which is what found this.
