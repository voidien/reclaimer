## 2026-11-17: a drone body carries no tools (drone takeover PR 3, first part, `drone-no-tools`)
The first of drone takeover PR 3's limits (`docs/design/plans.md`, "Next, drone takeover"; the owner's `ar1116-drone-body`: a tiny body with no tools). The other two, one inventory slot and the drone's top speed, are PR 3's next parts.

- **What it does.** While the body worn is a flown drone's (its core section is one of a drone body's own parts, `BodyRules.droneBody`), `BodyRules.canInstallSection` refuses any section that holds tool mounts (the Tool Claw, or a datapack's) as the wrong socket, and `canInstallModule` refuses any tool module as the wrong mount. Both go by the parts' data, not by item, so a datapack's tool is refused too. The body's own parts were already fixed in place by 2b.
- **Tests.** `DroneTakeoverGameTests.aDroneFlownAndLeftIsADroneAgainWithWhatItsBodyHeld` now also tries a Tool Claw in the claw's socket (refused, wrong socket) and a Salvage Tool on a tool mount (refused, wrong mount), and checks the body did not change.
- **Fault checks, 2 of 2 caught.** Without the section rule the Tool Claw went on ("the claw OK"); without the module rule a tool module met the empty claw socket's own refusal (`NO_SECTION`) in place of the wrong mount.

Not seen in a client: a server rule; the assembly screen shows a refused part with the message it already has for the wrong socket or mount.
