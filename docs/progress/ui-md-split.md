## Docs: ui.md's seven lines over 3,000 characters split into labelled sub-bullets, word for word (2026-12-03, ui-md-split)
- From: the owner's ask of 2026-12-03 (an idea the L123 fix's builder raised: ui.md had seven lines of 3,083 to 12,897 characters, which a range read cannot take in parts).
- **What changed:** `docs/design/ui.md`'s Hints, Keys, The screen (the Codex), HUD slots, Black holes seen from afar and Systems online bullets, and the plan order's paragraph, now keep their lead on the line and the rest in sub-bullets of 200 to 1,120 characters, each under a short bold label (the plan order's phases as plain bullets, since each names itself). No word moved or changed: a script cut each line only where given and checked that the pieces join back to the original; the labels are the only words added. The bullets' bold names, which tests cite in comments ("Systems online", "Config", "Units"), are kept.
- **Tests:** `tools/long_lines.py docs/design/ui.md` names no line now.
- Not seen in a client: docs only.

## Decisions pending (for the owner)
- (n1203n-da-ui-md-split-labels) Decided alone (wording and layout): the sub-bullet labels, and three cuts in the HUD slots bullet at semicolons inside one long parenthesis (the pilot's rows, about 2,800 characters with no sentence end), so that parenthesis closes two sub-bullets later.
