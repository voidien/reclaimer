# CC: Tweaked, in short

The computer's own Lua libraries, one line each, in Void Reclaimer's words. `help <topic>` has CC's full page.

## term, window
- term.write(s), term.clear(), term.clearLine(), term.setCursorPos(x, y), term.getCursorPos() -> x, y
- term.getSize() -> w, h (a computer is 51 x 19), term.scroll(n), term.setCursorBlink(b)
- term.setTextColour(c), term.setBackgroundColour(c), term.isColour() -> bool
- term.redirect(target) -> old, term.current(); a monitor works as a target
- window.create(parent, x, y, w, h [, visible]) -> a term-like box; .setVisible(b), .reposition(x, y [, w, h]), .redraw()
- print(...) adds a newline, write(s) does not, read([mask [, history]]) -> the line typed

## os, timers, events
- os.pullEvent([filter]) -> name, ...: waits for the next event; os.pullEventRaw also catches "terminate"
- os.queueEvent(name, ...) puts an event of your own in the queue
- os.startTimer(seconds) -> id, then a "timer" event with that id; os.cancelTimer(id)
- sleep(seconds): pauses; other events that arrive meanwhile are dropped
- os.getComputerID(), os.getComputerLabel(), os.setComputerLabel(s)
- os.clock() -> seconds this computer has run; os.epoch("utc") -> milliseconds; os.time(), os.day() -> world time
- os.reboot(), os.shutdown()

## Common events (name, then what follows)
- timer id; alarm id; key keycode held; key_up keycode; char text; paste text
- redstone; peripheral side; peripheral_detach side
- modem_message side, channel, replyChannel, message, distance
- rednet_message sender, message, protocol
- monitor_touch side, x, y; mouse_click button, x, y; mouse_scroll dir, x, y
- http_success url, handle; http_failure url, err; terminate (Ctrl+T)

## peripheral
- peripheral.getNames() -> every side and network name attached
- peripheral.wrap(name) -> a table of the block's functions, or nil
- peripheral.find(type [, filter(name, p)]) -> every wrapped match (multiple returns)
- peripheral.call(name, fn, ...) calls one function without wrapping
- peripheral.getType(name) -> types; peripheral.hasType(name, type) -> bool; peripheral.isPresent(name)
- peripheral.getMethods(name) -> list of function names; peripheral.getName(wrapped) -> its name
- Sides: top, bottom, left, right, front, back. Over a wired modem a block is named like "type_N" (e.g. "monitor_0"); a modem's getNamesRemote() lists them.

## fs, io
- fs.open(path, mode) -> handle or nil, err; modes "r", "w", "a", "rb", "wb"
- handle.readAll(), .readLine(), .write(s), .writeLine(s), .flush(), .close() (always close)
- fs.exists(p), fs.isDir(p), fs.list(dir), fs.makeDir(p), fs.delete(p), fs.move(a, b), fs.copy(a, b)
- fs.combine(a, b), fs.getName(p), fs.getDir(p), fs.getSize(p), fs.getFreeSpace(p), fs.isReadOnly(p)
- io.open(path, mode), io.lines(path), io.read() work the usual Lua way

## parallel
- parallel.waitForAny(f1, f2, ...) runs the functions together and returns when one ends
- parallel.waitForAll(f1, f2, ...) returns when all end
- Each function gets its own copy of every event, so a loop of os.pullEvent in each is fine.

## textutils
- textutils.serialise(t) / unserialise(s): Lua tables to text and back (also spelled serialize)
- textutils.serialiseJSON(t) / unserialiseJSON(s): JSON; textutils.empty_json_array for []
- textutils.formatTime(t [, 24h]), textutils.tabulate(...), textutils.pagedPrint(s), textutils.slowPrint(s)

## settings
- settings.define(name, {description=, default=, type=}), settings.get(name [, default]), settings.set(name, v)
- settings.unset(name), settings.save([path]) (default .settings); the shell command "set" does the same

## colours (also colors)
- white orange magenta lightBlue yellow lime pink grey lightGrey cyan purple blue brown green red black
- Each is a bit (1, 2, 4 ... 32768); colours.combine(...), colours.subtract(set, ...), colours.test(set, c)
- colours.toBlit(c) -> one hex digit, for term.blit(text, fg, bg)

## redstone (also rs)
- rs.getInput(side) -> bool, rs.setOutput(side, bool), rs.getOutput(side)
- rs.getAnalogInput(side) -> 0..15, rs.setAnalogOutput(side, n)
- rs.getBundledInput(side), rs.setBundledOutput(side, colours), rs.testBundledInput(side, c)
- A change arrives as the "redstone" event, with no side: read the sides again.

## rednet, modem
- rednet.open(modemSide) first; rednet.close(side), rednet.isOpen(side)
- rednet.send(id, msg [, protocol]), rednet.broadcast(msg [, protocol])
- rednet.receive([protocol] [, timeout]) -> sender, msg, protocol (nil on timeout)
- rednet.host(protocol, hostname), rednet.lookup(protocol [, hostname]) -> ids
- Messages may be tables; they are copied, not shared.
- Raw modem: m = peripheral.find("modem"); m.open(ch), m.transmit(ch, replyCh, msg), m.close(ch), m.isWireless()

## shell, programs
- shell.run(cmd, ...) -> bool: runs a program and waits; shell.execute(prog, ...) without splitting words
- shell.getRunningProgram(), shell.resolve(p), shell.dir(), shell.setDir(p), shell.path()
- arg / ... hold a program's arguments; require "name" loads name.lua beside the program or from rom/modules
- multishell.launch(env, path, ...) opens a tab on an advanced computer

## keys
- keys.enter, keys.space, keys.backspace, keys.up, keys.down, keys.left, keys.right, keys.tab, keys.leftCtrl, keys.a .. keys.z, keys.one .. keys.nine
- keys.getName(code) -> name; match a "key" event's code against these, never a number

## http (when the server allows it)
- http.get(url [, headers]) -> response or nil, err, failResponse; response.readAll(), .getResponseCode(), .close()
- http.post(url, body [, headers]); http.request(...) is the same but answers with an event

## Habits that save a crash
- A loop that never yields is killed after a few seconds: call os.pullEvent, sleep or a peripheral function in it.
- Check peripheral.wrap's nil before you call on it; a block can be broken or moved.
- Peripheral calls on a busy block can take a tick each; read once into a local.
