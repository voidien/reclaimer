area: CC: Tweaked

Each object of a `putAll` on the world copies its group's shapes map twice: on the server (`ArScene.add` builds a new `ArGroup` through `ArGroup.with`) and on the client (`ArMirror` applies each `Put` the same way), so a 256-object `putAll` at 20 a second makes about 120 MB/s of garbage. The fix: build the group once per batch on the server, and coalesce a bundle's `Put`s on the client (display-putall review, 2026-12-15). (`display-putall`, 2026-12-15)
