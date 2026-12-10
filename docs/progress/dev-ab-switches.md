## Tooling: the test client without Sodium, or on the GPU, for an A/B (2026-12-10, dev-ab-switches)

- `build.gradle`: `-PnoSodium` leaves Sodium off `runClient`'s classpath; `-PvglGpu` gives the game's JVM VirtualGL's preload with its EGL back end (`VGL_DISPLAY=egl`), so the client on Xvfb draws on the RTX 3080 instead of Mesa's llvmpipe. `tools/client-test/quick.sh start` passes them for `VR_NO_SODIUM=1` and `VR_GPU=1`. The owner installed the `virtualgl` package for it (`docs/machine.md`).
- The owner's ask (2026-12-10): do all three black hole sizes lose speed with Sodium? Under llvmpipe the stage `render/BlackHoleFar` read 5 to 29% slower with Sodium, but as much in its pure-Java vertex building as in GL, and with llvmpipe held to 4 threads the gap fell to 4 to 6%: llvmpipe's raster threads, busier with Sodium, crowd the render thread. On the GPU: 223/196/272 µs without, 237/204/280 µs with (small/medium/large in the full look), inside the drift of the same code measured three times. The full `perf-sweep.sh` on the GPU, warm: Sodium draws every scene faster (perf_parked -15% to perf_holo -52%, perf_all -40%) and no path of ours grew. A first sweep on a fresh client reads JIT warm-up as growth. Data: `~/Projects/reclaimer-audit/solo-1210/bh-sodium/`.
- `docs/debug-commands.md` (`start`), `docs/toolchain.md`, `docs/machine.md`.
- Tests: none, a dev-run switch; both were run: the frame cost report named the loaded mods each way, and the log named the RTX 3080 under `VR_GPU=1`.

## Decisions pending (for the owner)
- `n1210o-da-dev-ab-switches` (tools, decided alone): the two switches are `quick.sh` environment variables (`VR_NO_SODIUM`, `VR_GPU`) over Gradle properties (`noSodium`, `vglGpu`), as `noJei` is, rather than a new `quick.sh` command.

Known issues: none.
Not seen in a client: no player text; the client was run both ways for the A/B.
