## The Journal: "No objective now" wraps in its box
- With every milestone in reach reached, the Journal's Objectives box said "No objective now: you have reached every milestone in reach." on one line, which ran on past the box into the details beside it (seen at GUI scale 3, 1280 x 720). `ReplicatorScreen.renderObjectives` now wraps it to the box's width, a line every 10 px.
- Tests: none; the fix is drawing only. Seen in the client: the line wraps onto two lines, inside the box.
