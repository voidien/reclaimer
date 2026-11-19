## 2026-11-18: the Repair Arm mends worn blocks (i045)
Approved idea i045, which the owner put after block wear PR 9 in the stretch's briefing. Block wear gave ship blocks a condition, which the idea waited for.

- `body/RepairArm`: a worn block the arm is aimed at (`Modules.aim`, so a ship's block by its place in the ship, as the Swarm aims), a ship's or the world's, is mended a stage, when it is nearer along the aim than a shell of yours. Otherwise the arm works as before: the shell ahead, or else its own body.
- It mends as the Nanite Swarm does (`blockwear/SwarmMend.mend(player, pos, cause, energy)`, the Swarm's own call now one use of it): the same price in dust (a fifth of what the block is worth), paid once mended, an addon may refuse it (`BlockMendEvent`), and refusals are told as the Swarm tells them. It spends the arm's energy (`repairArmEnergy`) and has the arm's one-second cooldown.
- A new mend cause, `void_reclaimer:repair_arm` (`BlockWearStage.REPAIR_ARM`; `docs/design/extension-points.md`, the `BlockMendEvent` row).
- GameTest `RepairArmGameTests.anArmMendsAWornBlockItIsAimedAtBeforeItsOwnBody`: a damaged hull plating two blocks ahead is mended to worn at the Swarm's price with the arm's cause while the arm's own body stays worn, then to whole, and then the arm mends its body. The test listener now records a mend's cause at listed places (`TestEventListeners.MEND_CAUSES`).
- Docs: `docs/design/plans.md` (Tools), `docs/approved-ideas.md` (i045 built).

## Decisions pending (for the owner)
- **An aimed worn block comes before the arm's own body** (Running row `n1118c-arm-block-first`), as the Swarm mends what it is aimed at first. Aiming says what you want; to mend your own body, aim at open space or a whole block. The other way: your own body first, and blocks only when it is whole.
