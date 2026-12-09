## Relics: the earlier minds' two stories, the watch post and the unfinished order (2026-12-08, relic-stories-minds)

- The ambience plan's `relic-stories-minds` (the owner's answer n1207d-story-five: the five stories as drafted). Two built-in designs drawn from new templates in `tools/relic_templates/` (`watch_post.txt`, `unfinished_order.txt`; `.nbt` written with `python3 tools/relic_templates.py`), earlier minds' wrecks of the mind kind, medium (from 2,500 blocks), with the mind's medium loot and prize, each with two lockers and a data core whose log is still to come (relic-story-logs).
- **The watch post** (weight 2, 9 by 12 by 7): a casing station with a dish of 31 arrays at its north end, two smashed instruments facing it, a mast. It turns to face the nearest black hole: a new relic design tag `#void_reclaimer:faces_black_hole` (datagen `ModRelicTagsProvider`, the watch post in it) makes `Relics.build` take the quarter turns (`relic/RelicFacing.turnsToward`, config-free) that point a design's north end the nearest way toward the nearest black hole within one ring of the black holes' regions (`RelicFacing.RINGS`), from the black holes' field alone (seed and config, never a saved mass), so every chunk of the wreck agrees. With no hole that near it keeps its spot's heading.
- **The unfinished order** (weight 3, 11 by 17 by 5): a rock-clearing platform, its drill stopped in a lane through a wall of rock cut three parts in five, an open hold of ten cargo racks with cut rock, a cab with its core.
- Tests: `RelicFacingTest` (unit: the four headings, the longer offset winning, the turned north end really pointing at the target through the game's own rotations); GameTests `RelicGameTests.eachMindStoryCarriesItsProps` (both whole from their templates at damage 0, with their props, rock or arrays, lockers and core) and `theWatchPostFacesTheNearestBlackHole` (built 300 blocks east of the hole nearest spawn with a spot facing north, the dish lies west; the unfinished order at the same spot keeps north).
- Seen to fail: FAULTS_RESULT
- Docs: `docs/design/relics.md` (a bullet after "Clues, not labels"), `docs/design/extension-points.md` (the tag's row).
- Not seen in a client: the two wrecks' look and the watch post's heading, for the stretch's batch client check (`/void_reclaimer relic build watch_post`).
- Known issues: none. The tag's GameTest uses the built-in watch post rather than a test-pack design; the path is the same.

## Decisions pending (for the owner)

- (n1208k-mind-story-numbers) Numbers: the watch post weight 2 and the unfinished order weight 3, both medium (from 2,500 blocks) with the mind's medium loot and prize. Default: these.
- (n1208k-mind-story-shapes) Art: the two wrecks' shapes as drawn (the watch post's dish of 31 arrays at its north end; the unfinished order's lane of rock three parts cut, ten racks). Default: these until changed.
- (n1208k-watch-post-range) Gameplay: the watch post faces the nearest black hole within one ring of the black holes' regions (its own region and the eight round it), the nearest quarter turn; else its spot's heading. Default: this.
- (n1208k-faces-black-hole-tag) API: the relic design tag `#void_reclaimer:faces_black_hole`, so a pack's wreck can watch a hole too. Default: this tag.
