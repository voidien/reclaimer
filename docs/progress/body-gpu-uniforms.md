## Performance: body parts on the graphics card send only their own four uniforms a part (2026-12-12, body-gpu-uniforms)

- `client/render/body/BodyGpuParts.drawAll`: the frame's uniforms (`setDefaultUniforms`) and the render type's textures (`shader.apply()`) go up once for each render type, and each part then sets and uploads only its own model view, tint and two turned lights. Before, every part called `setDefaultUniforms` and `apply()`, and vanilla's `Uniform.upload` never skips a clean uniform (its `if (!dirty)` has an empty body in 1.21.1), so each part re-sent every uniform and re-bound every sampler.
- Measured (perf-1212b, the test client drawn on the 3080 with `VR_GPU=1`, `tools/client-test/perf-sweep.sh --scenes arena,perf_parked,perf_holo` three times on each side, each branch the other's baseline): `render/body/BodyGpuParts` in `perf_parked` (8 big bodies) 354 µs a frame median before (360, 354, 354), 227 after (235, 227, 226), 36% less; in `arena` 33 before, 28 after. `ab_swap.py` could not swap it (a new method), so the two sides are two client sessions.
- Tests: none new (GL state only; the maths, `BodyGpuMath.lightInPart`, is unchanged and tested). The shots of `perf_parked` from both sides match: the same colours and light on the Titans', Ships' and Shuttles' parts.
- Client look: (perf-1212b, the 3080) `perf_parked` before and after side by side, the eight parked bodies drawn alike (`~/Projects/reclaimer-audit/solo-1212b/sweeps/w99-3/perf_parked.png`, `w100-3/perf_parked.png`).
- Ref: `body-gpu-uniforms`.

## Decisions pending (for the owner)
- None.
