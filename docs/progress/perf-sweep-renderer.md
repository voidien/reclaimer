## Tests & debug tools: the perf sweep keeps its renderer and warns of one on the CPU (2026-12-12, perf-sweep-renderer)

- `tools/client-test/perf-sweep.sh` keeps the client's renderer with each run (`renderer.txt`, the `OpenGL Renderer` line of `run/logs/latest.log`) and warns on stderr when it is Mesa's llvmpipe or softpipe, drawing on the CPU; `perf_diff.py` opens with "renderers differ: X then, Y now" when two runs drew with different renderers, and "drawn on the CPU" when the later one did.
- Why: solo 12-12b's first sweep ran on Xvfb's llvmpipe (the test client draws on the CPU unless started with `VR_GPU=1`, `docs/machine.md`) and was compared with 12-10's run drawn on the 3080: every path read about 5 times dearer and a hologram fix was judged on numbers that measured the CPU's drawing. Nothing in the sweep or the diff said so.
- Tests: `tools/test_perf_diff.py` `test_runs_drawn_by_different_renderers_say_so`, `test_the_renderer_is_kept_and_a_cpu_one_warned_of`; both seen to fail with `tools/fault.py` (the warning's match broken; the differ line taken away).
- Not seen in a client: a tool's output only.
- Ref: `perf-sweep-renderer`.

## Decisions pending (for the owner)
- (n1212b-da-sweep-renderer) Decided alone (a tool): the perf sweep records the client's renderer with each run, warns of a CPU renderer, and the diff says when two runs' renderers differ, rather than refusing a CPU-drawn sweep (a sweep on llvmpipe still times our own CPU code fairly). Keep / Undo it.
