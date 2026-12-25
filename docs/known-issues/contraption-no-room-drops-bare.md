area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-23

A block of ours that keeps data on its own item (a tank's fill, a custom name, what a gone mod left unread) and rides a Create contraption (a bearing, a piston, a gantry) drops as a new one where the contraption stops at a block that can't be broken, as bedrock (any other it breaks to make room): Create drops such a block with no block entity. A Carved Block and a Cover Frame drop whole since `contraption-drops-whole`, and every piece of ship decor that holds items (a locker, cabinet, crate, shelf, Tool Hooks, Table, Suit Rack) since `rides-keep-contents` (`hull/DropsWhole`, `mixin/CreateContraptionDropsMixin`). Another block can ask for the same by that interface, once it is checked that Create does not move its contents as storage and drop them too: they would be there twice. (`contraption-drops-whole`, 2026-12-23)
