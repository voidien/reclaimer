## Tools: the Handbook's pictures in one sheet, and its rebuild (2026-12-15, mod-wiki-publish)
- PR 5 of the plan in `docs/wiki/README.md`. Reclaimer's Handbook no longer inlines each of its ~300 pictures as its own data URI: `tools/mod_wiki.py` packs every picture into one sprite sheet (281 textures, 32 px cells, 32 to a row: a 1024 x 288 PNG of 65 KB, made with PIL), inlined once in the page's style, and each entry's picture is an `<i class="pic">` with its `background-position`. The page holds one data URI (was 315) and is 274 KB (was 294 KB), still one self-contained file. The look is the same: each cell is drawn as the browser drew the lone picture (nearest-neighbour to 32 px, an animated strip's first frame, pixelated); entries with no texture keep the empty square.
- The stretch-end rebuild: `docs/wiki/README.md`, "Publish", gives both wikis' commands and pages (the Handbook: https://claude.ai/artifact/DpGg8ZWx4ytengyTSwuLEp, artifact `67c747ed-32cf-4f88-83d2-ee3cd5a3fe6d`; the CC wiki: https://claude.ai/artifact/Kh4UXunmr61ANo7dHSibZS), rebuilt at a stretch's end when game text, recipes, models, the mod list or `docs/wiki/` changed; `HANDOFF.md` points to it in one line.
- `docs/debug-commands.md`: the tool's row says the pictures are one sheet.
- Not seen in a client: the wiki is a page.
- Tests: `tools/test_mod_wiki.py` (2 new, 38 in all: at most a handful of data URIs, one cell for each pictured entry, a cell is its 16 px texture doubled pixel for pixel and a strip's first frame); 9 of 9 faults caught (`~/Projects/reclaimer-audit/mod-wiki-1214/mod-wiki-publish/FAULTS.txt`).

## Known issues
- None.

## Decisions pending (for the owner)
- (n1215c-da-wiki-publish-sheet) The sheet's cells are 32 px, drawn in PIL by nearest neighbour as the browser's pixelated scaling did, so the sheet carries the page's look rather than the textures at 16 px; a texture used by two entries has one cell. Keep or Undo it.
- (n1215c-da-wiki-publish-rebuild) The wikis' stretch-end rebuild is written in `docs/wiki/README.md`, "Publish", with a one-line pointer in `HANDOFF.md` (it had 184 characters to spare); the CC wiki's rebuild was written nowhere before. Keep or Undo it.
