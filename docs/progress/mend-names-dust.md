## 2026-12-21: A mend short of dust names the dust (`mend-names-dust`)

- The Nanite Swarm and the Repair Arm said "Not enough dust to mend it."; they now name every kind that is short ("Not enough Metallic, Silicate dust to mend it."), worked out as the Replicator's detail box does (`replicator/WhyNot.shortOf`). Fixes the known issue `mend-dust-no-kind`.
- Test: the Swarm's mend GameTest in `BlockWearGameTests` reads the line with Metallic alone short and with Silicate alone short. Faults: `mend-names-dust.txt`.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-mend-names-dust`.
- Known issues: none.
- Not seen in a client: one line on the action bar, read by the test.
