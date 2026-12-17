area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-17

A Hull Camera placed from an item that carries a camera's saved data (a creative pick-block copy with its data, a Create schematic printed in creative) keeps that camera's id, so two cameras share one: vanilla's `BlockItem.place` and Create's `BlockHelper.placeSchematicBlock` both load the copied data before `setPlacedBy`, which today only reads the id (`HullCameraBlock.java`, `setPlacedBy`). The fix (cam-block's review, 2026-12-17): give a fresh id in `setPlacedBy` even when one was loaded, matching `n1216i-da-camblock-new-id`; Sable's assembly, Create contraptions and the portal crossing set the block and load its data without `setPlacedBy`, so they keep theirs (`aCameraIdOutlivesAssemblyAndARestart` would show it). `/clone` and structure NBT would still copy an id. To be fixed before `cam-screen`.
