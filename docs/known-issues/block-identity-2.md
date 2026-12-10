area: UI and HUD

Control Panel block ids: `BlockFinder.find` searches on when the last place's chunk is not loaded, so a copy holding the same id (creative ctrl+pick of a block whose update tag carries it, /clone, a Create schematic print of a safe_nbt block) within 16 blocks can take the reference; it should answer "not found for now" then. Found in the xhigh review. (`block-identity`, 2026-12-09)
