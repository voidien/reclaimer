# Events

Some blocks tell a computer when something happens, so a script waits instead of asking over and over. Such a block has `listen()`
and `stopListening()`, and an "Events" table below. Call `listen()` once, then wait with `os.pullEvent`:

```lua
local fabricator = peripheral.wrap("left")
fabricator.listen()
while true do
  local event, side, recipe, made = os.pullEvent("vr_fabricator_done")
  print(recipe .. " is done")
end
```

- Every event's name starts `vr_`. Its first value is the name the computer knows the block by (a side, or a wired modem's name for
  it), as `peripheral.getName` gives it; the event's own values follow.
- `listen()` answers `false` if the computer was listening already, `stopListening()` `false` if it was not.
- Listening is not saved: a script calls `listen()` again when it starts, after the computer or the world restarts, and when the
  block's chunk loads again after unloading (the block is cut off from every computer then, as `peripheral` events show).
- A call to a block waits for the game's next tick, and CC drops an event that arrives while a program waits for one (it is not queued), so
  two events in one tick are heard as one by a program that makes a call after the first. A script that must call blocks when it hears
  keeps one thread that only listens and writes down what it hears, with `parallel.waitForAny` (`roll-call`), or asks its blocks before
  the action whose event it waits for and calls nothing between (`dispatch`), or, for the end of its own autopilot command, reads the end
  from the Helm after the fact (`getLastAutopilotEnd()`, matched by the `serial` that `getAutopilot()` gave the command: `dock`). A
  real-computer GameTest of such a script fires two events in one tick.
