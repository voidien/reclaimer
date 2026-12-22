area: Can strand a player or lose items (any area)
status: open
checked: 2026-12-21

A ship through the Atmospheric Portal is copied as blocks, and Sable deletes the entities in its plot with the old ship. So super glue, item frames (with what is in them), paintings, armor stands and minecarts aboard are lost. Found by reading the code, not reproduced. A way: carry the entities of `#sable:retain_in_sub_level` that are not contraptions or seats across as world entities at the landing, turned with the hull, before it is assembled there: Sable's assembly takes them into the new plot (`portal-joined-parts`, 2026-12-21).
