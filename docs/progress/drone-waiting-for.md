## 2026-11-18: a waiting repair drone says what it waits for, and the stretch's client look
The client look owed by this stretch's block wear PRs (8b, 8c, 9b) and `hud-ground-falling`, on main 01a44d343, with one wording fix it found.

- **Fix:** a repair drone short of what its work takes read "… Waiting wants Hull Plate" over its head, two verbs in a row. It now reads "… Waiting for Hull Plate" and "… Waiting for Metallic dust" (lang `hud.void_reclaimer.helper.wants` "for %s", `wants_dust` "for %s dust"; the key names and the CC `getDrones` field `wants` are unchanged). `docs/design/plans.md` (8c) says so.
- **Seen in the client:**
  - The holo "Vessel condition" readout (8b): "Not aboard a vessel" before assembly; after `sable assemble connected`, "Condition 80%", "Whole 3  Worn 1", "Damaged 1  Failing 0" for five Hull Plates, two set worn and damaged first.
  - G-force wear (9b): `debug shipspin 0 720 0` read 14 g with a 9.5 g load ("now 3.6 blocks a second, 2 resting"); the cracks grew from the ends, and in about five seconds all five blocks broke; the readout then said "No blocks that wear", "Missing 5 blocks", "Hull plating x5".
  - The drone's mark (8c): the line above, at 3 s (dust) and at 20 s (the block).
  - `hud-ground-falling`: dropped onto a large asteroid (0.2 g) with the dampener off: "HOVER", then "FALLING: DAMPENER OFF" on the way down, and no "FALLING" at rest.
  - "GRAV 0.2 g" at GUI 320 x 240 (`quick.sh hud`): one row. Its longest form, "GRAV 0.25 g", is 58 px in the 62 px right of the hotbar there (the pull is never over 1 g), so it never wraps; its known-issues line is gone.
- The four notes' "Not seen in a client" lines (`wear-holo`, `wear-drone-short`, `wear-g`, `hud-ground-falling`) now say what was seen.
- No new test: the change is two lang strings, which `TranslationKeysTest` already checks.

**Known issues** (also in `docs/known-issues.md`):
- The wear readout names a missing block from its id: a Hull Plate reads "Hull plating" (Running row `n1118c-wear-holo-lines`).
- `debug shipspin` and `debug shipspeed` say "Ship null" for a vessel with no name; `debug gforce ship` gives the id's first eight characters.
