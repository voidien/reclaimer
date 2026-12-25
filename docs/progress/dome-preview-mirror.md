## 2026-12-25: a mirrored dome is drawn right in Create's preview (`dome-preview-mirror`)
- The preview of a mirrored Schematic drew a dome that had been turned before with its blocks out of place; the printed dome was right. A schematic's plan sets a block and does not tell its block entity, so each piece kept the way it had faced and was turned a second time (`DomeBlockEntity.be`). Known issue `dome-mirrored-schematic-preview`, read by the review of `windows-domes`; its file is gone.
- Tests: `WindowGameTests.aMirroredPlanShowsADomeAsItIsPrinted` makes the two mirrored plans as Create's `SchematicHandler` does, for a dome that was turned and one that was not.
- Seen to fail: 1 of 1 fault caught (`tools/fault.py`): the piece facing east and mirrored was drawn a turn off.
- Not seen in a client: where each piece is drawn is what the model asks (`DomeBlockEntity.standing`), and the test reads that.
