## UI 2.5a: the HUD's scans and dust samples once a tick (2026-11-07)
- New `client/hud/PerTick`: a value the HUD works out at most once a client tick, shared by the frames until the next tick (a counter on `ClientTickEvent.Pre`), and worked out afresh within the tick for a new key (the body, compared by identity: a new level gives a new body) or a new number (a room). What a layer shows only changes on a tick, so this keeps ui.md's rule "nothing is rebuilt every frame" without changing what is drawn.
- Moved to once a tick:
  - the Storm Scanner's rock markers (`RockMarkerLayer`): the search for debris rocks within 48 blocks (`getEntitiesOfClass` each frame before), now a list of their positions;
  - the Dust Sensor's sample at the eyes (`DustSensorLayer`), which the markers and the top centre's lines each took once a frame, so twice;
  - the dust meter (`DustMeterLayer`): the kinds in order (each frame sorted the kind registry three to four times, and the inventory screen's rows once more), whether the body is in a cloud (a noise sample), and where the meter ends on the right (the top centre keeps clear of it).
- Tests: new `PerTickTest` (5): the frames of a tick share one value worked out once, the next tick works it out again, a new body or room does within the tick, keys are compared by identity, and a null (no sample outside deep space) is kept like any value. Fault check: dropping the tick from the comparison is caught (`theNextTickWorksItOutAgain`).
- `docs/design/ui.md`: the HUD rule names `PerTick`; the plan line splits 2.5 into a (this), b (the markers' order and labels) and c (the stacks' lines).
- **Seen in the client** (world vrui1, a full Mech with a Storm Scanner, in a Metallic cloud, a debris storm on): the cloud line, density bar and CORE/EDGE markers, the dust meter counting up, and the rock markers under each rock and at the screen's edges, as before.
- **In-game checklist:** in a cloud with a Dust Sensor, fly towards its core: the density, CORE and EDGE change smoothly; in a debris storm with a Storm Scanner, the rock dots follow the rocks.

## Known issues
- **Markers of different kinds put their labels over each other**: the death marker's "WRECK 756 b" and the Dust Sensor's "CORE 100 b" overlap when they point the same way, and a marker's label can sit on the top centre's weather line. Each marker layer keeps its own labels clear of each other (Wreck Finder, Ore Prospector) but not of the others'.
- The cloud scanner's outlines in the world (`client/render/CloudScannerRenderer`, not the HUD) still look up the clouds around the camera each frame; their shapes are cached.

## Ideas for the owner
- **One label placer for every marker layer**, so labels of different kinds never overlap (the known issue above): each layer would hand its marks to a shared list drawn last, the way the stacks place their pieces. It fits 2.5b, which moves the markers' labels to once a tick.
- **Milestone toasts at the top right cover the signal map** for a few seconds; the toast could go under the map, or the map could move down while one shows.
