area: UI and HUD

Control Panel block ids: `BlockIdentity.keepsAttachments` checks only that a save writes the id, not that it loads back: another mod's block entity whose loadAdditional skips super would hand out an id lost at the next restart, and `BlockFinder.find` then misses a block that never moved. Fix: a real round trip (create + loadWithComponents, then existing). Found in the xhigh review. (`block-identity`, 2026-12-09)
