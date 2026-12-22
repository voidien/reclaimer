## 2026-12-22: Remote control, a shell charged on a pad passes the signal on again (`pad-shell-relays`)
- A Remote Shell wearing a Range Module, left in low power on a Charging Pad, came out of low power but stayed off the signal network: its owner's shell list was not told until the next level save or link. The list now hears within a second (`Links.relayed`, from the shell's own once-a-second look), whatever charged or drained the shell. It is written only when the shell starts or stops passing the signal on.
- Tests: `RangeModuleGameTests.aDarkShellChargedOnAPadPassesTheSignalOnAgain`, which also has the shell drop off the list as it goes dark.
- Seen to fail: FAULTS_RESULT
- Not seen in a client: nothing drawn changed. `link shells <player>` prints whether a shell relays.
- Known issues: none new; `pad-charges-body-2` is fixed.
