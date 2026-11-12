## The Anchor label over a distance number is gone (i184, 2026-11-12)

- Nothing to build: the shared label placer of 2026-11-11 (`HudKeepOut.label`) already fixed it, and the entry only waited for a shot. Shot now with `quick.sh hud anchorlabel marks`: at all eight GUI sizes the three Anchor labels ("Anchor Omega 112 b", "Algol Anchor 113 b", "Anchor Mintaka 113 b") stack a line apart, and none sits over another's distance. i184 is off `docs/approved-ideas.md`.
- Still as the known issue says: at GUI 427 x 240 the top label comes right up under Jade's box.

## Ideas for the owner

- **i161 (one label placer for every marker layer) reads as built too:** every marker layer has placed its label through `HudKeepOut.label` since 2026-11-11. If nothing more was meant by it, it can come off `docs/approved-ideas.md`.
