## Play test: lag rehearsal 3, the data path end to end (2026-12-12, rehearsal-1211c-3)

- How: `mp.sh` with `lag 120 30`, Dev seated flying the `scene ship`, Tester2 held on its deck, let go and left standing, a console kick and rejoin, then each side's bundle (script: the audit folder's `rehearsal3/run.sh`).
- Bundles: Tester2's and Dev's `/vrclient record bundle`, the server's autorecord bundle on `debug record stop` (01:02:35) and the hand-made `debug record bundle` (01:02:37): 4 zips, names distinct. `playtest_report.py` on the zips alone (as the owner will get them) reported the newest server recording and named the older one left in the folder (from the spin check).
- Dev seated at the Helm while it flew: 0 snaps, "carried, not snaps: 50 (50 riding void_reclaimer:helm_seat)" (rehearsal 2: 16 false snaps). 0 pull backs.
- Tester2 held on the deck, let go, left standing: 0 pull backs; carried 15 (3 held matching last speed, 12 on a vessel matching last speed); 3 snaps left, all in the 2 s after the let-go while the deck sped up (11 -> 18 -> 27 b/s): the vessel column was empty for 2 samples (feet 1-1.7 blocks over where it had stood; the probe reads the client's place against the server's deck pose, which differ under lag).
- The kick: "left: 1 (1 kick) / KICK: \"rehearsal kick\"". Server log: the kick and two plain disconnects; no errors but the known mixin annotation warning.
- No grace lines (no too-quick packet in this run). TPS min 18.9.
- Report cosmetic: the Bundles section names a server bundle by its stamp ("20261212-010235-server"); the mod diff lists the clients' Sodium/Fabric API as "none" on the server (decided: list all).
- Idea row: `n1211w-idea-vessel-after-letgo` (keep the vessel a few seconds after a let-go).
- Decisions pending (for the owner): none.
- Ref: `rehearsal-1211c-3`.
