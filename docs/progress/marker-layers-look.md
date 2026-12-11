## UI: a client look at the marker layers moved onto the base (2026-12-11, marker-layers-look)

- The batch look for `marker-rocks`, `marker-wreck-finder`, `marker-relic-scanner`, `marker-ore-prospector` and `marker-way-home`. Those five landed with "Not seen in a client", since no change was meant to be seen. This note changes no code.
- Client look: test client `vrtest` in w88, on `main` at ea4517cf3, a Titan body (`body preset @s titan`), one sensor at a time in `bridge 0` (`body fit`).
  - Debris rocks: `scene perf_items` with a Storm Scanner. Each still rock shows an orange blob with its dark outline and no label (cropped and zoomed 4x).
  - Ore Prospector: at the large Metallic asteroid that `asteroid locate large` found. Squares show in each ore's colour, labelled "Iron Asteroid Ore 61 b", "Redstone Asteroid Ore 60 b" and so on, matching `debug prospect`.
  - Relic Scanner: one ping (J). Diamonds show for each size, labelled "Small wreck 1853 b", "Large wreck 3691 b", "Huge wreck 7513 b" and so on, two pinned to the screen's edge. When the scanner was swapped out, the marks went at once (`shown`).
  - Wreck Finder and the way home: not seen. The test world has no wreck or shell, and reaching the return gate on Earth needs the portal set up. Their unit tests (`WreckFinderLayerTest`, `WayHomeLayerTest`) cover the marks.
  - No before shot was taken on the old `main`. The looks match the shapes, colours and labels in `docs/design/ui.md`.
- Tests: none; this is a look only.
- Known issues: none.
- Ref: `marker-layers-look`; the five PRs 642a7b701, 175f85adb, 9c6828679, 8e7b95724, ea4517cf3.
