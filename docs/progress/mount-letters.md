## Each empty mount on the Body tab has a mark of its own (2026-11-23, mount-letters)
**Asked by:** the owner's Build it on the Running page, 2026-11-22, row `n1121f-mount-letters` (its line leaves `docs/approved-ideas.md`).

**Built:** an empty mount in the Body tab showed the first letter of its kind, so Core and Cosmetic were both "C" and Storage and Sensor both "S"; on the Drone Hull a new player could read the C as a core mount. Each kind now shows two letters of its own: Cr (Core), Th (Thruster), St (Storage), Sn (Sensor), Tl (Tool), Cm (Cosmetic), Ut (Utility). They are lang lines (`body.void_reclaimer.kind.<kind>.mark`), so a translation picks its own. Hovering names the kind, as before.

**Defaults taken alone (on the Running page, `n1123a-mount-marks-choices`):**
- Two letters, not a faint icon of the kind: no kind has an icon yet, and seven new icons are an art job.
- The letters chosen: the first letter and the consonant that tells it from its neighbour.

**Tests:** `MountMarksTest` (every kind has a lang mark, of one or two letters, and no two alike). A client look only, so no GameTest.

Seen to fail: one fault, caught (Sensor given Storage's mark in the generated lang file).
