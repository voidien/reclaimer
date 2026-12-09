## Body: the Mech step leaves the old Drone as a Remote Shell (2026-12-08, drone-shell-at-swap)

- A core section that takes the main body from the Drone's size class to a bigger one (the Mech torso; not in a shell, nor with a body docked) leaves the old Drone ahead of the player as a Remote Shell of its own parts, issued ones and all, each where it was (row n1207a-drone-after), instead of handing them to the inventory. A module on the old core that the new core takes with it (the Mk II core) goes to the new body, as before, so the shell has no core module until one is fitted. A part the shell can't hold (its parent went to the new body) goes to the inventory as before, and the chat line names those modules only.
- `BodyRules.leftBehind(old, oldLayout, next)` (pure) builds the shell's body; `Bodies.installSection` spawns it with `BodyHost.shellAhead` once the swap is made, and says so in chat: "Your old Drone stays beside you as a Remote Shell, its parts and all: link to it to fly it again."
- It is an ordinary shell: the shell list (`Links.note`) and the death screen see it, and it saves and loads as any shell does (the shells' restart tests).
- Tests: `OldDroneShellGameTests.theMechStepLeavesTheOldDroneAsAShellToLinkTo` (the swap hands out none of the old parts; one shell, the Drone's sections, its issued hull, all its modules but the core; the shell list knows it; a link to it is a Drone; a wake back). `BodyGameTests.mechTorsoSwitchesTheLayout` now checks the inventory gains none of the Drone's modules, and the chat line naming returned modules (n1124c) moved to `ExtensionGameTests.datapackChassisSetsTheLayout`, a swap to a smaller size class, which leaves no shell.
- Docs: `docs/design/body.md`, `docs/design/plans.md`.
- Not seen in a client: one chat line and the shell appearing at the swap; owed to the stretch's batch client look.
- Old wording: none.
- Known issues: no restart test of its own (the shell is an ordinary `BodyHost` shell; see the decided row).

## Decisions pending
- n1208j-shell-core (open): the old Drone's shell has no core module, since the Mk II core goes to the Mech. Default taken: none (the player fits a made core; issued ones fit no shell). Options: keep; put the issued Mk I from the inventory into the shell at the swap; give the shell a new Mk I core.
- n1208j-shell-which-swaps (open): which swaps leave a shell. Default taken: only a main body leaving the Drone's size class for a bigger one. Options: keep; every swap to a bigger size class (Mech to Ship too); never in a shell, as now.
- n1208j-da-shell-restart (decided alone): no restart test of its own; why: the shell is made by `BodyHost.shellAhead`, the same as the Remote Shell item's, whose save and load the existing shell restart tests already cover.
- n1208j-da-shell-line (decided alone): a gray chat line, "Your old Drone stays beside you as a Remote Shell, its parts and all: link to it to fly it again."; why: chat can be read again, as the swap's returned-modules line.
