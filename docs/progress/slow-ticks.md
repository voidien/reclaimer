## Debug: debug slowticks, where a frozen tick goes (2026-12-11, slow-ticks)

- The owner's ask (2026-12-11), after a freeze on the T14 during `scene orbit launch` that `/neoforge tps` showed only as a mean (89 ms a tick over its window, Deep Space 17 ms): get a handle on the tick's cost. Nothing caught where one long tick went: `debug tickcost` times our own handlers and `debug shipcost` Sable's step, both as means and worsts.
- `debug slowticks [ms] [seconds]` (read only, `debug/SlowTicks`): for 60 s (or the seconds given, up to 1,800) a daemon thread looks at the server thread every 2 ms and takes its stack while a tick has run past 50 ms (or the ms given), or the next tick is that late to start (a stall between ticks: chunk work, a save; not the wait for the next tick's time, nor a catch-up straight after a slow tick, `SlowTicks.stalled`). Then, in chat and the log (`[slowticks]`): the slow ticks and stalls, the worst of each and its game tick, the frames the samples were in most as shares (the topmost frame, and the topmost of ours, Sable's, Create's or Minecraft's: `SlowTickStacks`), and in the log a stack from the middle of the worst tick. `debug slowticks stop` reports at once. At most 20,000 samples are kept. With no watch running the server pays two field writes a tick.
- Docs: `docs/debug-commands.md` (a row after `debug tickcost`).
- Tests: `SlowTickStacksTest` (new: the shares most first, the owning frame, the stall rule against the wait and a catch-up).
- Seen to fail: FAULTS_PLACEHOLDER
- CLIENT_PLACEHOLDER
- Known issues: it watches the server thread only; a freeze of the client's own (the render thread, Sable's client physics) needs `/vrclient framecost` or a profiler. `Thread.getStackTrace` stops at a safepoint, so a share can lean to the nearest safepoint's frame.
- Ref: `slow-ticks`, after `quick-gui-hud-mode` (5fcb1d766).

## Decisions pending (for the owner)
- n1211b-da-slow-ticks: `debug slowticks` built at once on the owner's ask to get a handle on the freeze: a read-only server-thread sampler armed for a set time (default 50 ms over, 60 s), reporting shares of frames; no profiler mod added (spark is not in the dev runs). Decided alone (debug aid).
