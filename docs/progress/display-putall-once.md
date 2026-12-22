## 2026-12-22: CC: Tweaked, a batch of drawings builds its layer once (`display-putall-once`)

- **What changed:** each object of a `putAll` on the world display copied its whole layer twice on the server and twice on the client, about 120 MB of garbage a second for a program that redraws 256 objects at the full rate. The server now checks and puts a batch in one go (`ArScene.addAll`), and the client gathers the objects of one layer and builds it once, when it is next read (`ArMirror`). What a program may do, what it is told and what is sent are the same.
- **Tests:** `DisplayPutAllTest`: 3,000 random batches do what their objects would one at a time, through every refusal, and a full batch put again makes under 500 kB on each side. `WorldDisplayTest`: a mirror read only once in seven steps holds the same as one read after every step. Seen to fail: 6 of 6; with the layer built again for each object, a batch of 256 makes 3.2 MB on the server and 7.5 MB on the client.
- **Fixes:** the known issue `display-putall-copies` (found in the review of `display-putall`, 2026-12-15).
- **Not seen in a client:** nothing looks different; the display GameTests run in the joined check.
