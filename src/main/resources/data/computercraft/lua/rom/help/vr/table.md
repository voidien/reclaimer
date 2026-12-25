# Table

Type `void_reclaimer:table`. Read-only: only a hand lays an item on a table or takes it, so a computer reads what lies there and can't move it (no hopper, funnel or inventory function reaches it either).

- `getItem()`: what lies on this table: `{ name, displayName }`; nil when nothing does, and nil and `"unread"` when the table keeps an item of a mod that is gone. A long table is several blocks, and each has its own item
