## 2026-12-22: The model kit, 3D models made in code (`model-kit`)
- `tools/art/models/`: a spec file a model, and one command (`node tools/art/models/kit/check.js ID`) that writes the game's files (GeckoLib or block model JSON, texture, accent mask, animation), refuses faults (parts floating free, faces in one plane, a loop that jumps, a sheet out of bounds) and draws a still from those files. `sheet.js` makes contact sheets; `truth/truth.js` loads the files with GeckoLib and Minecraft themselves and compares every face with the drawing.
- `test_models.js` holds the game's files to their specs, in `tools/verify.sh`, which now also runs the art tests when a model or texture changes.
- `asset_list.py` marks a module whose spec is here "made in code (model kit)". It also lists the Comet Dust icon, which stood only in the generated files, so running the tool dropped it; and it writes plain line ends, as the file in the repo has.
- The kit was made and used outside the repo first, for the models the next PRs bring in, each with its spec. Row n1221q-da-model-kit.
- Tests: `kit/selftest.js` (every refusal, seen both ways) and `test_models.js`, all well.
- Seen to fail: a box moved in an exported model and one texel changed by one shade were both named by `test_models.js`.
- Not seen in a client: no game file changes here.
- Known issues: none.

## Decisions pending (for the owner)
- (n1221q-da-model-kit) The kit and the specs live in the repo, so a model can be changed later from its source; only the exported files would have been the other way.
