## Tools, Mission Control opens a section from the owner's own word in the link (2026-12-04, mission-section-aliases)

- Mission Control's page now opens a section from a word in the link: `#cc`, `#perf`, `#performance`, `#computercraft`, `#helm` or a
  retired id opens `#sections/ID` in its place (`history.replaceState`, so Back goes to the view before the link). A word no section
  has shows `No section called "x". Tap one below.` above the chips.
- The words come from the section map (`tools/mission/sections.json`): `sections.SectionMap.link_words()` gives each section's one-word
  area words and aliases and every retired id whole; `collect.collect_sections` carries them as `link_words` and the slim snapshot's
  glance as `sections_aliases` (651 bytes now). The page matches an id, an id or label as normalised, then those words, with the same
  normalising as `sections.norm` (lower case, punctuation as a space, no plural s).
- Tests: `SectionPage.test_a_word_in_the_link_opens_its_section_and_back_returns` (node harness: `#cc`, `#perf`, `#performance`,
  `#ComputerCraft`, `#helm`, a retired two-word id, `#nonsense`, and Back after each) and `test_the_words_a_link_may_use_stay_small`.
  Faults, 5 of 5 caught: the lookup skipped, the alias match skipped, `location.hash` set in place of `replaceState`, retired ids of two
  words dropped, ids carried again in the words.
- Client look: at 390 px in the headless shell (`tools/mission/look.py`, a test server on 8797): `#computercraft` became
  `#sections/cc` with the CC chip outlined; `#nonsense` showed the amber line above the chips.

## Decisions pending

- n1204p-da-mission-section-aliases-1: the words come from sections.json (its aliases, one-word area words and retired ids), so a new
  alias in the map is a new link word with no page change.
- n1204p-da-mission-section-aliases-2: only one-word words are carried (651 bytes, not the plan's 300: the map has about 45 one-word
  words; words of two or more are left out but for retired ids), because a typed link holds one word and the slim snapshot sends them on
  every refresh.
- n1204p-da-mission-section-aliases-3: any hash that is not a view opens the Sections tab (the match or the "No section called" line),
  where it opened Now before, since a word in the link is always a section's name.
