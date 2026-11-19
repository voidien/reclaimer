## 2026-11-18: the Probe Launcher's aim boxes show a whole coordinate
A known issue from the Probe Launcher's screen picture (i072, 2026-11-12, `docs/known-issues.md`): the three aim boxes were 38 px wide, so they showed five characters, and any coordinate of six or more lost its sign and front digits ("-268150" read "68150").

- `client/screen/ProbeScreen`: the boxes fill their row, X and Z 59 px wide (eight characters whole, "-9999999", past the HUD's too-far-out line at 4,000,000) and Y 38 px (five, "-2032", deep space's floor), each label over its own box (`boxX`, `boxWidth`). The Aim button moves out of the row, into the button column under Map, beside the coils' second row (`AIM_BUTTON_Y`); it still hides while the launcher is blind.
- `ProbeLabelsTest`: each box shows its longest coordinate whole, the boxes stand apart inside the panel and clear of the Aim button, and each label fits over its own box. Seen to fail with 38 px boxes.
- `docs/design/ui.md`: a line for the aim boxes. The known-issues line now says only what is left: a coordinate past 9,999,999 either way still loses its sign while not being typed (the made-up aim of `/vrphoto screen probe`, -29,999,999, shows it).

Client look: 2026-11-18 in the test client, `/vrphoto screen probe` at GUI 2 (640 x 360): the Z box showed "29996000" whole, X showed "29999999" without its sign (the made-up -29,999,999 is nine characters, as the known-issues line says), Y "319", each label over its own box, and Aim under Map clear of the boxes (`quick.sh gui`: no overlaps). Also seen in the same run: `scene launch`, the smoke leaves the launcher barrel's mouth, so that half of the "Still to look at" line is closed; the helper drones in `scene drones` were too far off to judge their noses, so that half stays.

**Decisions pending (for the owner):**
- `n1118e-probe-aim`: the Aim button moved to the button column under Map so the boxes get the whole row (kept), or the boxes drawn in the kit's own inset frame, which would show nine characters (the world's edge) but look unlike every other text box. I took the move: it fits every coordinate short of 10,000,000 and keeps vanilla's text box.
