-- quick.sh ccrun's runner (quick-ccrun), put on the computer as `vrrun`: `vrrun PROGRAM [ARGS...]` runs the program as the shell would,
-- with everything it shows also written to /vrrun.out, then writes "ok" or "failed" to /vrrun.done. CC's shell has no pipes, so the
-- terminal is wrapped: each write and blit is noted, and a move to another line or a scroll is noted as a line's end.
local args = { ... }
if #args == 0 then
    printError("Usage: vrrun PROGRAM [ARGS...]")
    return
end
fs.delete("/vrrun.out")
fs.delete("/vrrun.done")
local out = fs.open("/vrrun.out", "w")
local function note(text)
    out.write(text)
    out.flush()
end

local native = term.current()
local tee = {}
for key, fn in pairs(native) do tee[key] = fn end
tee.write = function(text)
    note(tostring(text))
    return native.write(text)
end
tee.blit = function(text, fg, bg)
    note(text)
    return native.blit(text, fg, bg)
end
tee.scroll = function(n)
    if n > 0 then note(string.rep("\n", n)) end
    return native.scroll(n)
end
tee.setCursorPos = function(x, y)
    local _, at = native.getCursorPos()
    if y ~= at then note("\n") end
    return native.setCursorPos(x, y)
end

term.redirect(tee)
local ok, ran = pcall(shell.run, table.unpack(args))
term.redirect(native)
if not ok then
    note(tostring(ran) .. "\n")
    printError(ran)
end
out.close()
local done = fs.open("/vrrun.done", "w")
done.write((ok and ran) and "ok" or "failed")
done.close()
