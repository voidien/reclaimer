# Wall Shelf and Tool Hooks

Type `void_reclaimer:shelf`. Read-only, as a Table: only a hand puts a thing there or takes it. A shelf has six places and the hooks four, counted from 1 at the top left.

- `getPlaces()`: how many places it has
- `getItems()`: what is on each place that has something, by its number: `{ name, displayName }`
- `getUnread()`: how many things of a mod that is gone it keeps and can't show
