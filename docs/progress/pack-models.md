## 2026-12-22: The models of the Diver's Waker, Crew and Lifter packs (`pack-models`)
- `geo/section/` has `waker_pack`, `crew_pack` and `lifter_pack` (salvaged) and the same with `_mk2` (clean), as the bodies page has them: every cube at the page's place, size and turn, in the page's colours. Files only: no item, socket, recipe or behaviour. Their bones and what each does: `docs/design/body.md`, "The other three packs' models".
- What the four packs' specs share moved to `tools/art/models/specs/section/_pack.js`; the Runner's files came out byte for byte the same.
- Changes to a shape: none but these. Faces that lay in one plane with a neighbour's are grown or shrunk by 0.03 to 0.12 of a unit so they do not flicker (as on the Runner). The Lifter's crate is left out: it will be the carried block, and an empty bone `load` stands in its place. The page's slow sway is not in the files: each pack stands as the page has it at rest (the Waker's boom folded back, the Crew's mast leaning back 6 degrees with its ring turned 25, the Lifter's hands up). The Lifter's hands hang on its fore arms, and its cog is a bone, where the page had them loose or fixed; neither moves anything.
- Bones: Waker 9, Crew 6, Lifter 10, with the root.
- Tests: `PackModelTest` (was `RunnerPackModelTest`, now all four packs in both looks): the bones' tree, the back plate flat on the hatch, all of it standing out, the Lifter's load midway between its hands; 6 of 6 faults caught. What moves has to keep 0.9 of a unit off the hatch, not 1 as before: the Waker's coil is 0.98 off. The kit's self-test, `test_models.js`, the five art tool tests and `fastTest` pass; GeckoLib itself loads all eight files with every face where the kit draws it (`truth.js`).
- On both Divers with Cogwheel Crown, storage, thrusters and tools on, 16 moments of each move, how deep a pack goes into the body in units of the Diver's file (1 is 0.04 of a block):
  - Standing: clear, but for the plate in its hatch (0.4 at most).
  - Helmet: the Waker's frame up to 0.4 walking, 1.1 running, 0.5 braking; the Crew's case 0.2, 0.9 and 0.2; the Lifter's hinge block and shoulders 0.6 running only, and 0.1 into the crown.
  - Boots, as the heels swing up: Waker 0.7 walking and 0.3 running, Crew 0.7 and 0.2, Lifter 0.2 and 0.1 (the Runner 0.8 and 0.4).
  - Left tank: Crew 0.2, Lifter 0.2. Arms: clear.
  - Seated: the Diver has no seated pose and stands through the Helm's chair; the packs go 1.3 to 2.3 into its backrest and seat, the Runner too.
- Nothing of this was mended: the page's shapes leave no room, and the Diver's running nod is what reaches the packs.
- Not seen in a client: there are no pack items yet; looked at in the kit's pictures, alone and on both Divers.
- Known issues: none filed.
- Left: the items and what each pack does (`runner-pack` first, then Waker, Crew, Lifter).

## Decisions pending (for the owner)
- (n1222z-q-pack-models-helmet) **A running Diver's helmet dips into the pack behind it.** Before: only the Runner had a model, and it clears the helmet. Taken: the shapes you picked are kept; the helmet goes up to 0.05 of a block into the Waker, 0.04 into the Crew pack and 0.03 into the Lifter while running. Options: (1, recommended) keep it, too small to notice; (2) the helmet nods less while a pack is on; (3) move those packs 0.05 of a block back on a longer plate.
- (n1222z-q-pack-models-empty-hands) **The Lifter with nothing to carry.** Before: the page always shows it with a crate. Taken: its hands stay up, open round nothing, until its behaviour is built. Options: (1, recommended) the arms fold down behind the back when empty; (2) hands stay up; (3) hands rest on the shoulders.
