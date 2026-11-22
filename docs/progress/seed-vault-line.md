## The Seed Vault says what it is for under its name (2026-11-22, `seed-vault-line`)
The Seed Vault was the one module with no stats line saying its work and no tooltip: only the Replicator's description said "Heavy. Spires near you work twice as fast while you carry it." It waited on the Seed Vault's role, which is settled now (the Vault's log names the greenhouse). One lang line under its name, from the Replicator's words (`t1121a-seed-vault-line`, "Build it" on the Running page, 2026-11-22).
- Closes: t1121a-seed-vault-line

- **The line.** `item.void_reclaimer.seed_vault.tooltip`: `Utility module: heavy. Spires near you work twice as fast while you carry it.` (78 characters, with the kind first as the tool, sensor and link modules have it). It goes through `ModuleItem`'s `DescribedItem.describe`, as the other modules' do, so no code changed. The range ("near", a config: `seedVaultRange`) has no number in it; "twice" is the code's own (`SpireBlockEntity` pulses twice), not a config's.
- **Tests.** `DescribedItemTextTest` lists `seed_vault`: it must have a name and a line of at most 170 characters. `ItemTooltipGameTests.aToolASensorALinkModuleAndTheCortexShowWhatTheyDo` reads the real stack's tooltip for the line.

Seen to fail (`tools/fault.py`, 2026-11-22): 3 of 3 caught, each by its own message. The baseline GameTest `aToolASensorALinkModuleAndTheCortexShowWhatTheyDo` passed before the faults.
- The key renamed in the lang (`item.void_reclaimer.seed_vault.tooltip` made `...tip`): caught by `DescribedItemTextTest.everyDescribedItemHasANameAndALineThatFits` ("seed_vault has no line item.void_reclaimer.seed_vault.tooltip") and by the GameTest ("seed_vault shows no line item.void_reclaimer.seed_vault.tooltip").
- The line's text emptied: caught by `DescribedItemTextTest` (the same message, a blank line counts as none).

Not seen in a client: the line on a Seed Vault stack. The GameTest reads the stack's tooltip lines as a hover reads them, not a screen.
