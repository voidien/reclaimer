## 2026-12-22: The model kit measures where a part touches its body (`pack-clearance`, the owner's "Build it" on n1222z-idea-pack-clearance-tool)
- `node tools/art/models/kit/clearance.js BODY PART...`: for every animation, how near a section (a pack) or a bone of the body (a helmet, a boot) comes to the rest of the body and its modules, or how deep it goes in, with the pose, the two bones and the second. How: `kit/HOWTO.md`.
- It poses the body as `frames.js` draws it: what the two share moved to `kit/body.js` (the Waker's pictures of two animations came out byte for byte the same). Cubes are measured as solids (`geom.js`, `gap`): the true gap between two boxes, or the shortest push that would part them. What touches at rest is told once.
- **What it finds for the four packs,** on the Diver with Cogwheel Crown and a module on every mount, 16 moments a move, deepest in units of the Diver's file (1 is 0.0425 of a block), salvaged / clean:

| Pack | Boots, walking | Boots, running | Helmet, walking | Helmet, running | Helmet, braking | Helmet, seated | Tanks |
|---|---|---|---|---|---|---|---|
| Waker | 0.94 / 0.98 | 0.89 / 0.97 | 0.34 / 0.37 | 0.82 / 0.86 | 0.42 / 0.46 | 0.49 / 0.56 | clear |
| Crew | 1.10 / 1.31 | 0.66 / 0.86 | 0.20 / 0.13 | 0.69 / 0.62 | 0.24 / 0.20 | 0.27 / 0.24 | 0.20 / 0.14 |
| Lifter | 0.66 / 0.72 | 0.55 / 0.55 | clear | 0.39 / 0.31 | clear | clear | 0.16 / 0.08 |
| Runner | 0.98 / 1.05 | 0.99 / 1.07 | clear | clear | clear | clear | clear |

- Also: the Waker's frame goes 0.22 / 0.26 into the helmet while strafing. Every pack is clear of the body in the two idles, flying ahead and back, out of power and at work with a tool. The worst is the Crew's case at a walking heel, 0.056 of a block.
- Against the figures taken by hand (`pack-models.md`): the same places. The boots read deeper here (up to 1.31, by hand 0.7) and the running helmet a little less (0.86, by hand 1.1): the two do not measure the same way, and more moments change it little (0.87 at 32). By hand the Lifter touched the crown by 0.1; here nothing goes over 0.05 into it. New since then: the seated pose, where the Waker and the Crew meet the helmet.
- Nothing was mended: the packs' shapes are the owner's picks (n1222z-q-pack-models-helmet).
- It measures cubes, not what is seen: a corner deep inside another cube counts though no one sees it. Turns that code gives a pack's bones in the game are not in it: a pack stands as its file has it. No Helm or seat is measured.
- Tests: `kit/selftest.js` (run by `test_models.js` in `tools/verify.sh`): five gaps of boxes worked out by hand, and a small body with a pack and a sliding head: the hatch left out, what touches at rest, how deep and when, the report's words, a gap across a corner, a bone not measured against the one it hangs on.
- Seen to fail: `tools/fault.py`, 6 of 6 caught: edges left out of a gap, a depth read as none, the hatch counted, the first moment taken for the worst, a bone measured against its holder, and near places skipped (missed at first; the corner case was added for it).
- No client look: a tool only.
