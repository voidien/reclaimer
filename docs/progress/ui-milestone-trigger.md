## UI 4.5a: the milestone advancement trigger (2026-11-07)
- The owner's call on the plan page (2026-11-06): our own advancement tab mirrors the milestones and vanilla's tabs stay. This first PR is the trigger it is built on; the tab itself (datagen) is 4.5b.
- New extension point: the criterion trigger `void_reclaimer:milestone` (`replicator/MilestoneTrigger`, registered in the new `registry/ModTriggers`). Its optional `milestone` names one (a bare name is ours, through `ModCodecs.ID`); with none, any milestone meets it.
- `replicator/MilestoneAdvancements` fires it on `MilestoneReachedEvent`, and at log-in for every milestone the player has, so a save from before this, and an advancement a datapack adds later, catch up. `command/ModCommands` `milestone grant` fires it too, since a command grant posts no event.
- GameTest `ExtensionGameTests.theMilestoneTriggerMirrorsAMilestone` (x 197_500) with the test pack's `void_reclaimer_test:milestone_mirror`: reaching Awakening meets it, and so does the catch-up after `advancement revoke`. `ExtensionPointsListedTest.everyAdvancementTriggerIsListed` keeps `docs/design/extension-points.md` current.
- Known, debug only: `/void_reclaimer milestone revoke` leaves the mirror advancement done; `/advancement revoke` takes it.
- **In-game checklist:** none to see yet: the tab comes in 4.5b.

## Decisions pending (for the owner)
- **A command grant meets the advancement** (made without the owner): `milestone grant` fires the trigger, so a test world given milestones by command shows them in the tab; a revoke leaves the advancement, as vanilla's advancements outlive what earned them.
