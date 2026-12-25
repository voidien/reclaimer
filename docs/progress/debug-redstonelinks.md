## 2026-12-25: what else is on a redstone link's two items (`debug-redstonelinks`)
An idea of the reviewer of the Hull Redstone Link, built under the standing yes for read-only debug commands.
- `/void_reclaimer debug redstonelinks [pos]`: the link you look at, and the 12 nearest others on its items: where, how far as the world measures it, sending or receiving, how strong, in reach or not.
- Tests: `RedstoneLinksReadoutTest` (the words), `RedstoneLinksReadoutGameTests` (Create's link and a hull link, in reach and out).
- Not seen in a client: chat lines only; the test reads the same ones.
