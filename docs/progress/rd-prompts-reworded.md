## 2026-12-22: Every Retro Diffusion prompt passes the word check (`rd-prompts-reworded`)
- 35 of the 36 prompts the check left out are reworded in `tools/art/asset_list.py`: ores are lumps and nuggets, not veins and flecks, and no prompt says "transparent" or "pixel art" (the owner's trials of 2026-12-22 showed those words spoil a picture). The logo keeps its words: it has to name the mod, and no job draws it.
- The prompts are not tried: only a paid run shows what they give.
- Tests: `test_rd_generate.py`, `test_no_row_of_ours_has_a_banned_word`, new; the test of a refused row writes its own bad row.
- Seen to fail: an ore's prompt with "flecks" put back.
- Not seen in a client: tool data only.
- Known issues: none.
