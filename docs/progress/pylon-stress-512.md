## A Climate Shield pylon needs 512 SU per RPM (2026-11-12, i009, the owner's answer)
- The config default `earth.pylonStress` is 512 SU per RPM, up from 128. At a Quantum Receiver's 128 RPM a pylon needs 65,536 SU, so four pylons on one Receiver need exactly the 262,144 SU of a complete shell (`receiverMaxStress`), where 128 had let four pylons run on a quarter of one. The Dyson Sphere then matters until the last pylon, not only until the first sectors are healed. The comment on the config line says so.
- A world keeps what its config file says: the default reaches only a config that has no line for it yet, so an existing world's pylons need what they did unless its file is changed. (The T14's measure that raised the question: 125 trusses, 6.25% of the shell, gave a Receiver the 16,384 SU one pylon needed.)
- `ClimateShieldGameTests.fourPylonsNeedTheWholeStressOfACompleteShell` pins the relationship from the defaults: a pylon is 65,536 SU at the Receiver's RPM and four are the whole of `receiverMaxStress`. The existing pylon tests, which build a complete shell, pass unchanged.
- The config comment is the option's tooltip in the generated `en_us.json`, so that file changed too (`ConfigNamesTest` caught it when the ship ran `fastTest`).
- Docs: `docs/design/earth.md` (the pylon's charging bullet) and the (i009) line of `docs/approved-ideas.md`, which is gone.
- Fault-checked: 2 of 2 faults caught by the assertion meant for each: the default put back to 128 ("a pylon needs 65,536 SU at the Receiver's RPM, not 16384.0") and the Receiver's complete-shell stress halved ("four pylons need the whole of a complete shell: 262144.0 of 131072.0").

## Decisions pending (for the owner)
- None: the owner chose 512 on the Running Decisions page.

## Known issues
- Nothing was played to see how long a 512-stress pylon takes to charge a world's first Receiver: with a partial shell a Receiver gives stress in proportion to its trusses, so one pylon now needs a quarter of a complete shell before it turns at full speed (the default charge waits while the shaft is still).
