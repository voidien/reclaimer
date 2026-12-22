## 2026-12-22: The Retro Diffusion tools cut animations by the size asked for, send no transparency, and can use RD's Craft styles (`rd-tool-pictures`)
- The picture half of the audit of our RD tools (the money half: `rd-tool-faults`).
- **The animation cutter was wrong.** RD's effects sheet is 4x4 frames of the size we ask for; we looked for one frame or four in a row and cut across the artwork. Frames are cut by the requested size now and four are taken, evenly spread. A sheet that does not divide, or has too few frames, is refused and kept as RD sent it.
- **A restyle sent transparent pictures**, which RD does not take (207 of the 379 textures we could send). Clear pixels turn white, the background RD's prompts ask for; glass and the portal keep their colour.
- `--image-tier craft` uses RD's newer Minecraft styles for 16x16 icons and tiles, at half the price. In the owner's third trial (2026-12-22, `rd_try3.py` in the audit folder) its icons were the best of the three rounds. Its tiles were not seamless as RD's page says (11 of 12 showed an edge), so the tool still asks for joined edges; whether RD heeds that is the owner's next small run. The default stays RD Plus until the owner chooses.
- Asking for more variants than a style makes at once says so and asks for the most it makes; RD cut the number without a word.
- The rest of RD's reply is kept beside the raw pictures. The Craft styles put a block's model and an id for follow-up jobs there.
- Tests: `test_a_sheet_that_does_not_fit_is_kept_and_not_cut`, `test_craft_tier`, `test_a_restyle_sends_no_transparency` and a stricter `test_animated_icon_becomes_a_vertical_strip` in `tools/art/test_rd_generate.py`, against its fake server, which now sends RD's real sheet layout.
- Left: the shared words added to every prompt, the palettes and which reference icons to send are art choices, so they wait for the owner. The findings: `~/Projects/reclaimer-audit/solo-1221q/rd-audit/`.
- Not seen in a client: tools only.
