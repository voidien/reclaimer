## The Journal's first objective has its hint on two lines (2026-11-24, journal-hint-two-lines)
**Asked by:** the owner, Running page row `n1124d-journal-hint-cut` (answered 2026-11-24: "Build it: the first objective's hint wraps to two lines").

**Why:** the Journal gave each objective's hint one line, and the Starship hint ended at "Reach Expansion, mine a rock for ...".

**Changed (client only):** `ReplicatorScreen.renderObjectives` draws the first objective's hint on two lines where one would cut it (a third line's worth ends in dots; the tooltip still has it whole). The rows' places are in the new `client/screen/ObjectiveRows`. `docs/design/ui.md` says so.

**Defaults taken alone:** the box is no taller. With three objectives and a two-line first hint, the rows under it move down a line and the last row shows no hint line (its tooltip has it). The other way was a taller box and a log list one row shorter.

**Tests:** `ObjectiveRowsTest` (a short hint leaves the rows as they were; a long one takes two lines and the box ends where it did; two objectives keep both hints).

**Fault checks:** 2 of 2 caught. `ObjectiveRows.of` always giving one line: two tests said "expected: <2> but was: <1>". Every row keeping its hint: "the last row gives up its hint line".

**No reviewer:** client only, a layout.

**Client look:** in the replay world's Journal the Starship row reads "Reach Expansion, mine a rock for" and "andesite and iron, and make a...", First Launches keeps its hint, Dense Swarm shows its title, numbers and bar, and the log list under them is where it was.

**Known issues:** none new.

- Closes: n1124d-journal-hint-cut
