## A decision-page skill and builder (i131; 2026-11-12)

- `.claude/skills/decision-page/SKILL.md`: when a page is due, what a row holds, the check for an earlier answer, how to publish a new page and the running one, and how to read and move answers. `HANDOFF.md`'s running-page rule points at it.
- `tools/decision-page/build.py` with `template.html`: `build` makes the page from a JSON file of rows and refuses rows that would lose an answer (an id used twice, under two options, two options with the same words); `extract` reads the rows back out of a published page, so no session depends on another's scratchpad; `answer` moves a row to the top of "Answered already".
- Tests: `tools/decision-page/test_build.py` (five), run by `tools/verify.sh` when the folder changes. Checked by hand: the live Running Decisions page (Version 37), extracted and built again, differs only in two places I changed on purpose (the answered list's sentence, and the jump link to it showing only when the list exists).
- Not done: the running page itself has not been republished from this tool yet; the next session that adds a row will be the first.
