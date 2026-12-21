## 2026-12-20: A wreck is named "Wreck", not "Remote Shell" (`wreck-name`)
- The survival playthrough of 2026-12-20 (item 93): looking at the Mech's wreck on Earth, Jade named it "Remote Shell", the body host entity's name, though it is only a wreck holding the old body's contents.
- `link/HostRole.nameKey`: a wreck's translation key is `entity.void_reclaimer.body_host.wreck` ("Wreck", through `ModLangProvider` and `runData`); a shell and a mirror keep `entity.void_reclaimer.body_host` ("Remote Shell"). `link/BodyHost.getTypeName` reads it from the synced role, so Jade, death messages and anything else naming the entity call a wreck a wreck; a custom name still wins (`Entity.getName`).
- Tests: unit `HostRoleTest.onlyAWreckIsNamedAWreck`. Faults (`tools/fault.py`, light lane): the wreck's key given to every role, and the wreck given the shell's key: 2 of 2 caught.
- Not seen in a client: the wreck's Jade line, to look at with a wreck in view (kill a linked shell, or `debug` a death as the Mech) in a later client look.

## Decisions pending (for the owner)
- (n1220d-da-wreck-name) Decided alone (wording): a wreck (a body host whose role is a wreck) is named "Wreck" wherever the game names the entity (Jade, death messages), not "Remote Shell"; shells and the body's mirror keep "Remote Shell". Undo it: every body host named "Remote Shell" again.
