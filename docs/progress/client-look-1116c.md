## The stretch's five debug commands, seen in a client (2026-11-16 evening)
- On main 9cb92c517, in the headless client (`tools/client-test/quick.sh start`, world `vrtest`, the dev body a Mech), with `quick.sh cmd`:
  - `debug issued @s` printed three lines: "Dev is on starter issue 0, in the main body", "In the body: 0 issued (0 of this issue, 0 of another)" and "In the inventory: 0 issued (0 of this issue, 0 of another)".
  - `debug held @s` printed "Dev: not held".
  - `fabricator info ~ ~ ~` printed "No Fabricator at 20000, 204, 20000".
  - `debug helm at ~ ~ ~` printed "No Helm at 20000, 204, 20000".
  - `body fit @s void_reclaimer:storm_scanner head 1` printed "void_reclaimer:storm_scanner did not fit: TIER_TOO_HIGH", so the named form reaches the Body tab's rules.
- Every line came back whole and in plain words, except one: `body fit` names a refusal by its code (`TIER_TOO_HIGH`). That wording is older than this stretch (47e10ed09).
- Not looked at: a Helm, a Fabricator or a hold read in this world. The GameTests read those lines whole.

## Ideas for the owner
- **`body fit` could name a refusal in words (2026-11-16, from the client look):** "did not fit: TIER_TOO_HIGH" could read "the Mech's tier is too low for it", as the Body tab says. It would be a small lang change in `ModCommands.fitModule`.
