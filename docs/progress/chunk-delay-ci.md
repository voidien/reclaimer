## Slow chunks on CI
- The T14's idea. Both suites are clean at `--chunk-delay 40`: the Aero suite since #468, and the main suite now that `villagersGatherWhenItGoesUp` waits for its chunk and the chunk-speed test stands aside. The workflow `Slow chunks` runs them.
- **Decided alone:** weekly and by hand, not on every push. It takes longer than the build, a red `main` stops everything, and it finds a kind of fault that doesn't arrive with each merge.
