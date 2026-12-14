## Tools: the CC wiki page on a phone (2026-12-14, cc-wiki-mobile)
- The owner's ask of 2026-12-14: the CC wiki page (`tools/cc_wiki.py --html`) reads well on a phone. Below 800px wide the side menu becomes a bar at the top with the search box and a "Contents" button that opens the section list (tapping a link closes it); the text is 16px and the menu links are about 44px tall to tap. Every table sits in its own sideways scroller, and a table with a header row stacks on a phone: each row becomes a block, each cell labelled with its column ("Function", "What it does", "Used by", "Class"). Long code names wrap rather than widen the page. The desktop layout is unchanged.
- The tool now writes the viewport and `claude:search` meta tags itself (they were added by hand before publishing).
- Tests: looked at in a headless Chromium at 390 x 844 (top, the open menu, the Helm's method table) and 1280 x 800; at 360px wide the page is 345px, no sideways scroll. `tools/test_cc_wiki.py` checks the viewport tag and that every table is wrapped; 2 of 2 faults caught (`~/Projects/reclaimer-audit/cc-wiki-1214/mobile/faults.txt`).
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- None.
