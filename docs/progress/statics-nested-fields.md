## statics-nested-fields: the warm-statics scan sees nested classes too (2026-11-27)

Test code only. From the read-only sweep agent of 2026-11-27 (its candidate 4); no owner decision in it.

- **What was so:** `GameTestStaticsTest` finds a GameTest class's `static` fields that are not `final` (a warm GameTest
  server keeps them set between runs). Its pattern matched fields four spaces in only, so a nested class's field was never seen.
- **Now:** the pattern takes any multiple of four spaces. No such field stands today, so the list (`KNOWN`) is unchanged. The
  fixture has a nested class and one inside it; the javadoc's count of `static final` collections is the real one.

Faults caught: 1 of 1 (the pattern back to four spaces only: "expected: <[before, flag, at, deeper, deepest]> but was: <[before, flag, at]>", two tests).

Not seen in a client: test code only.
