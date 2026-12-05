## Tools, Mission Control's Sections tab can group sections by the six showcase worlds (2026-12-04, mission-section-worlds)

- The Sections tab has a two-choice switch above the chips: "By area" (the default, the game sections then "Building the mod") and
  "By showcase world", which groups the same chips under Blocks, Bodies, Earth, Factory, Ships and Space (the wings of the showcase
  world, the map's `world` field), then "Not in a world" for the rest. Every chip appears once, and the open section stays outlined.
  The choice is kept across the page's refreshes, as `remember()` keeps a fold (in memory, for the tab). It is a view setting only.
- Data: `collect.collect_sections` carries each section's `world`; the slim snapshot's glance carries `sections_worlds` ({id: world},
  a section in no world left out, about 150 bytes) beside the list rather than in each entry, because the entries would have taken the
  section list past its 4 KB cap (4145 bytes on the busy-day fixture).
- Tests: `SectionPage.test_the_switch_groups_the_chips_by_showcase_world_and_keeps_the_choice` (node harness: the default, a tap, two
  refreshes, a tap back; ships under Ships, held with Body and Control under Bodies, every chip once) and
  `test_the_worlds_ride_beside_the_list_and_stay_small`, and the collect test reads each section's `world`. Faults, 4 of 4 caught: the "Not in a world" group dropped, the choice
  forgotten at the next render, `sections_worlds` left empty, collect giving every section "none".
- Client look: at 390 px in the headless shell (`tools/mission/look.py`, a test server on 8798, light scheme): both views, the switch's
  two halves side by side with the chosen one outlined, the seven world headings in the divider style, chips two to a row.

## Decisions pending

- n1204p-da-mission-section-worlds-1: a view switch only, and "By area" stays the default, because the area view is the one every
  other part of the page (links, Now's line) is written for.
- n1204p-da-mission-section-worlds-2: the worlds ride as `sections_worlds` beside the list, not as a `world` in each entry as planned,
  because the entries pushed the section list past its 4 KB test cap; the aliases already ride the same way.
- n1204p-da-mission-section-worlds-3: the choice lives in memory for the tab (like every fold `remember()` keeps), not in the
  browser's storage, so a reload goes back to "By area"; the page keeps no storage today.
- n1204p-da-mission-section-worlds-4: held bodies sit under Bodies, as the map's `world` says, where the plan's test said "ships and
  held under Ships"; the map (mission-sections-map) is the record, and moving held is a one-word change there.
