area: Can strand a player or lose items (any area)
status: open
checked: 2026-12-21

A ship through the Atmospheric Portal is copied as blocks. Of the entities in its plot, Sable deletes the super glue with the old ship (`#sable:destroy_with_sub_level`) and puts the others out into the level the ship left: item frames (with what is in them), paintings, armor stands and minecarts stay behind at the portal, and a bearing or piston started again on the far side lets go of what was only glued. Found by reading the code, not reproduced. A way: carry those of `#sable:retain_in_sub_level` that are not contraptions or seats across, turned with the hull, into the new ship's plot (`portal-joined-parts`, 2026-12-21).
