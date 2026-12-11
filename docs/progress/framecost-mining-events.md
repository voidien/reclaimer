## Tools: `/vrclient framecost` times the mining and item tooltip events (2026-12-10, framecost-mining-events)

- The rest of the backlog's `n1201g-framecost-mining-events`, built under the standing yes for read-only debug aids; its first half, Drilling's player tick and TooltipWidth, landed with the screen-ticks pick. Each tick that the client's player mines, `PlayerEvent.BreakSpeed` and `HarvestCheck` run on the client's thread, and `ItemTooltipEvent` runs each frame a tooltip shows. None of their handlers was timed, so a mining or inventory frame could hide a cost.
- Each handler is now split, as Drilling's player tick was: the subscribed method starts a probe, calls `...Timed` and ends the probe. Nothing else in them changed. The new rows:
  - break speed: `asteroid/Drilling`, `body/Modules`, `space/ZeroGMining` and `salvage/HeavySalvage`, each "... break speed on the client";
  - harvest check: "asteroid/Drilling harvest check on the client";
  - item tooltips: "TankTooltips tooltip", "ArchiveTooltips tooltip", "KeptUnreadTooltips tooltip", "IssuedPartTooltips tooltip", "registry/BlockItemTooltips tooltip" and "input/ClientNaniteController tooltip".
- `FrameCostCoveredTest` now counts `ItemTooltipEvent` among the per-frame events, and `PlayerEvent.BreakSpeed` and `HarvestCheck` among the common tick events. A new handler of either kind without a probe fails it, as does a mining probe ending under another class's name. Its scans also check that they still find `TankTooltips#onTooltip`, `ClientNaniteController#onTooltip`, `ZeroGMining#onBreakSpeed` and `Drilling#onHarvestCheck`. The `/vrclient framecost` row in `docs/debug-commands.md` names them, and the backlog marks the idea built.
- Tests: fastTest passes. Faults, 3 of 3 caught by `FrameCostCoveredTest`: ZeroGMining's break-speed probe removed, TankTooltips' probe removed, and Drilling's break-speed probe ended under Modules' name.
- Not measured in a client this stretch: the rows show only while a player mines or a tooltip is shown, and a probe costs two `nanoTime` reads only while a framecost run is going.

## Decisions pending (for the owner)
- None.

Known issues: none.
Not seen in a client: a debug row's timing only, no player text.
