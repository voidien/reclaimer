## Held bodies: a held body that saves keeps no saved hold (2026-12-09, held-save-leaves-live)

Red `main` on GitHub, run 48383051357 (on 73fe817b3): `aBodyHeldInTheWorldIsHeldAgainWhenItLoads` failed with "the pig kept its saved hold once held", at game tick 48002. The server autosaves every 6000 ticks: the save at 48000 fell inside the test's 5-tick wait, and saving a held body (`HeldEntityMixin` on `saveWithoutId`, `Holds.beforeSave`) left the `saved_hold` attachment on the live body, still held.
- `Holds.afterSave`, from a new `RETURN` inject on `saveWithoutId`: once the tag is written, a body still held drops its saved hold. The saved tag keeps it, so loading is unchanged. A live hold no longer sits beside a saved one (`debug held` read it as waiting).
- GameTest `HeldWorldGameTests.aHeldBodyThatSavesKeepsNoSavedHold`: saves a held pig on demand and checks the tag has the hold and the body none. Seen to fail: `tools/fault.py`, 1 of 1 caught (the `afterSave` call dropped: "the pig, still held, kept a saved hold after it saved").
- `HeldRuleGameTests.aPointFieldKeepsItsUpExactly` read the saved hold off the live pig after a save, the leftover this removes: it now reads it from the saved tag.
- Not seen in a client: server only.

## Decisions pending (for the owner)
- None.
