## 2026-12-21: The Cloud Scanner key says when there is no Dust Sensor (`cloud-scanner-needs-sensor`)

Found by reading the code in the known-issues sweep.

- Only a body with a Dust Sensor sees the outlines of clouds, but the key said "Cloud scanner: ON" or "OFF" in any body, and nothing appeared. It also switched the saved setting, which starts on: one press before the first sensor was fitted and the outlines stayed hidden once it was.
- With no Dust Sensor it now says "No Dust Sensor installed.", as the pulse key does, and leaves the setting alone.
- Test: `ScannerKeyTest`.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-cloud-scanner-needs-sensor`.

Not seen in a client: the line is the pulse key's own, on the same action bar.
