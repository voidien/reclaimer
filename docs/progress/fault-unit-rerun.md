## fault.py runs a unit fault's test even when Gradle thinks it up to date (2026-11-15)
- A unit fault in a file the test task does not track as an input (here `docs/CC_PERIPHERALS.md`, before cc-doc-listed made it one) left `./gradlew test` "up to date": no test ran, and `tools/fault.py` said "Proved nothing: no test ran" for a fault the test does catch. A unit fault now runs `./gradlew test -q --rerun --tests FILTER`, so its test always runs.
- Tools only. `tools/test_fault.py` asserts the flag. The same fault, run again with it: caught ("[HoloPeripheral.setContactMap]").
