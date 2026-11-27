## gclick-reads-scale: the test client's GUI clicks count by the run directory's own scale (2026-11-27)

A tool fix from the replay sitting of 2026-11-27 (stretch 11-27). Tools and a skill only.

- `tools/client-test/quick.sh gclick`, `gsclick`, `ghover` and `gdrag` multiplied GUI coordinates by 3 whatever the game's
  GUI scale was. The replay's run directory has `guiScale:2` (a 640 x 360 GUI, which `quick.sh gui` prints): two clicks
  there landed a third too far out, on nothing, and the search text typed after them went into JEI's box. Nothing said so.
- They now multiply by `guiScale` from `run/options.txt`, and by 3 when the file is missing or says auto (0), which is 3
  in the 1280 x 720 window. `quick.sh hud` puts that same scale back when its sheet is done.
- `tools/test_quick_gui.py` runs `gclick 100 50` beside a stand-in for `xt.py`: 200 100 at scale 2, 300 150 with no
  options, auto, or 3.
- The `client-test` skill says where the scale comes from.
- Not covered: `quick.sh scale N` changes the running game's scale until it closes, and `gclick` goes on counting by the
  file's.

Faults caught: 1 of 1 (the scale fixed at 3 again: "'click 300 150' != 'click 200 100'").

Not seen in a client: a tool; its test runs without the game.
