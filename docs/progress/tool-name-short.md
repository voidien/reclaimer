## The tool module's name fits right of the hotbar on the smallest GUI (2026-11-14)
- The active tool module's row right of the hotbar (`client/hud/ModuleHudLayer`) was cut on the smallest GUI ("Mechani...": 44 px beside the icon), a known issue from UI 2.4. Where the full name does not fit beside the icon it now shows a short name in the HUD's short-form style: DRILL, SALVAGE, SWARM, HARVEST, COLLECT, TORCH, REPAIR, LASER and TRACTOR for the nine built-in tool modules. The short name is the item's lang key with `.short` after it (`item.void_reclaimer.mechanical_drill.short`), so an addon's or a resource pack's module can have one too; a module with none is cut as before, and a module the player renamed keeps the name they gave it.
- Unit test `HudShortFormsTest.everyToolModulesShortNameFitsBesideItsIconOnTheSmallestGui`: each of the nine has a short name, and it fits the room right of the hotbar at GUI 320 less the icon (`ModuleHudLayer.NAME_LEFT`).
- Docs: `docs/design/ui.md`, "HUD slots".

## Known issues
- This replaces the known issue "The tool module's name right of the hotbar is still cut on the smallest GUI".

## Decisions pending (for the owner)
- **The tool modules' short names.** Default taken: one word in capitals, as the HUD's other short forms are ("DMP ON", "PWR 19%"): DRILL, SALVAGE, SWARM, HARVEST, COLLECT, TORCH, REPAIR, LASER, TRACTOR. Seven capitals is the most that fits beside the icon. Undo or change: the nine lines after "Matter Harvester" in `ModLangProvider`.
