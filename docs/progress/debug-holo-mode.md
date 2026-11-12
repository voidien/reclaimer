## Debug: `holo <pos> mode <id> [setting]` (idea i179, 2026-11-12)

The owner's yes to idea i179. A Holo Projector could be put into an addon's mode only by CC or `/data merge`. The `holo` command now
has `mode <id> [setting]`: it calls the same `show` the API offers, so the mode refreshes at once, and it takes any id, so a mode
nothing registered can be shown too (kept, doing nothing, as a removed addon's would be). Registered ids are suggested.

Tests: `HoloGameTests.theHoloCommandShowsAnyMode` (main suite, at 132,300). Fault check, caught: the setting dropped ("the setting reads").

Not seen in the game: the command was run only by the GameTest.
