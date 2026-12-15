-- vr.assist: what the assist program is made of, kept apart so it can be read and tested (in the folder vr, as a program's require looks
-- first beside the program, where "assist" is the program itself). The assist program talks with a language model over
-- this computer's HTTP API: the computer's maintenance daemon, which helps write and fix programs for this computer and the blocks on it.
--
--     local assist = require "vr.assist"
--     print(assist.name())     --> Depot Runner (the label), or "unit 7"
--
-- It sends what the player types, the computer's name and the reference ("help vr/index") to the address in the setting assist.url,
-- billed to the key in assist.key. Nothing is sent until the player sets a key and says yes once. (Void Reclaimer's own library: it is
-- not part of CC: Tweaked.)

local assist = {}

assist.URL = "https://api.anthropic.com/v1/messages"
assist.VERSION = "2026-10-21"
assist.MODELS = { haiku = "claude-haiku-5-5", sonnet = "claude-sonnet-5-5" }
assist.MAX_TOKENS = 4096
-- Seconds to wait for the connection; a reply of a few lines takes a few seconds.
assist.TIMEOUT = 120
assist.SESSION = "/.assist/session.json"
assist.INDEX = "/rom/help/vr/index.md"
-- CC: Tweaked's own API in short ("help vr/cc-api"): sent to Haiku only, which knows CC's libraries less well than Sonnet.
assist.SHEET = "/rom/help/vr/cc-api.md"

--- The name the daemon answers to: the computer's label, or "unit" and its id when it has none.
function assist.name()
  local label = os.getComputerLabel and os.getComputerLabel()
  if label and label ~= "" then
    return label
  end
  return "unit " .. tostring(os.getComputerID and os.getComputerID() or "?")
end

--- The model id for a short name ("haiku" or "sonnet"), or nil for any other.
function assist.model(short)
  return assist.MODELS[short]
end

--- How the daemon speaks, by the "assist voice" the player picked: log (the default) or chat. Either way it is the computer's daemon.
assist.VOICES = {
  log = 'Voice: terse log lines, like a system daemon. No greetings, no apologies, no filler. Start a status line with "> ". Say what you checked, what you found and what to do next.',
  chat = "Voice: relaxed and friendly, in plain sentences, as the computer's daemon talking with the player who looks after it. Still short and to the point: say what you checked, what you found and what to do next.",
}

--- Who the daemon is and how it speaks: the second system block, after the reference, so a new label or voice leaves the reference's
--- cache whole. voice is "log" or "chat"; any other is log.
function assist.persona(name, voice)
  return table.concat({
    'You are the maintenance daemon of a ComputerCraft computer in the Minecraft mod Void Reclaimer. The computer is named "' .. name .. '" and you speak as it.',
    "Your job: help the player write and fix Lua programs for this computer and the Void Reclaimer blocks attached to it: ship helms, thrusters, sensors and stations.",
    assist.VOICES[voice] or assist.VOICES.log,
    "Length: at most 12 lines unless you are showing code. The screen is 51 characters wide, so keep lines short.",
    "Plain ASCII only: no Markdown headings, bold, lists with symbols or tables, no emoji, no curly quotes. Put code in ```lua fences.",
    'Facts: the reference above lists every Void Reclaimer function on its blocks. Use only functions you find there or in CC: Tweaked\'s own API. If you are not sure a function exists, say so and point to "help vr/<topic>". Never invent a function, a block or a number.',
    "Tools: list_peripherals shows what is attached; call it before writing code for a block. read_docs reads a block's page of the reference before you use its functions. list_files and read_file read this computer's files. write_file saves a program; the player is asked before a file is replaced. check compiles a file: run it after each write_file and fix what it reports.",
    "run_program runs a command on this computer once the player says yes, and hands back what it printed, then what it drew on each monitor. Say in one line what it will do first. Keep runs short: a program still going after the seconds you give is stopped, though what it told a block to do goes on.",
    "Before you give a program that moves a ship or changes a block, say in one line what it will do.",
    "You know nothing of the world's story. If asked, say it is outside your logs.",
  }, "\n")
end

-- The text of a file, or nil.
local function slurp(path)
  local file = fs.open(path, "r")
  if not file then
    return nil
  end
  local text = file.readAll()
  file.close()
  return text
end

--- The reference the daemon works from: "help vr/index", read from the ROM. Nil if this computer has none.
function assist.index()
  return slurp(assist.INDEX)
end

--- CC: Tweaked's API in short: "help vr/cc-api", read from the ROM. Nil if this computer has none.
function assist.sheet()
  return slurp(assist.SHEET)
end

--- The request: the reference first and cached, then (for Haiku only) the CC sheet, cached too, the persona after them, the conversation,
--- and low effort (a chat, not a long task). No sampling settings: this API version refuses them.
function assist.body(messages, model, name, index, voice, sheet)
  local system = {}
  if index then
    system[#system + 1] = {
      type = "text",
      text = 'Void Reclaimer reference (the same text as "help vr/index" on this computer):\n\n' .. index,
      cache_control = { type = "ephemeral" },
    }
  end
  if sheet and model == assist.MODELS.haiku then
    system[#system + 1] = {
      type = "text",
      text = 'CC: Tweaked API in short (the same text as "help vr/cc-api" on this computer):\n\n' .. sheet,
      cache_control = { type = "ephemeral" },
    }
  end
  system[#system + 1] = { type = "text", text = assist.persona(name, voice) }
  local body = {
    model = model,
    max_tokens = assist.MAX_TOKENS,
    system = system,
    messages = messages,
    tools = assist.TOOLS,
    output_config = { effort = "low" },
    cache_control = { type = "ephemeral" },
  }
  if model == assist.MODELS.sonnet then
    -- A declined request is retried on a model chosen by the service, so the player gets an answer.
    body.fallbacks = "default"
  end
  return body
end

--- The headers for a request with this key and model.
function assist.headers(key, model)
  local headers = {
    ["x-api-key"] = key,
    ["anthropic-version"] = assist.VERSION,
    ["content-type"] = "application/json",
  }
  if model == assist.MODELS.sonnet then
    headers["anthropic-beta"] = "server-side-fallback-2026-07-01"
  end
  return headers
end

--- Sends a request and waits for its answer: the status code and the text, or nil and why it did not get through. tick, if given, is
--- called four times a second while it waits. Ctrl+T ends the wait with the error "Terminated", as it ends any program.
function assist.send(body, key, url, tick)
  url = url or assist.URL
  local ok, err = http.request({
    url = url,
    method = "POST",
    body = textutils.serializeJSON(body, { unicode_strings = true }),
    headers = assist.headers(key, body.model),
    timeout = assist.TIMEOUT,
  })
  if not ok then
    return nil, err
  end
  local timer = os.startTimer(0.25)
  while true do
    local event, a, b, c = os.pullEvent()
    if event == "http_success" and a == url then
      local code, text = b.getResponseCode(), b.readAll()
      b.close()
      return code, text
    elseif event == "http_failure" and a == url then
      if c then
        local code, text = c.getResponseCode(), c.readAll()
        c.close()
        return code, text
      end
      return nil, b
    elseif event == "timer" and a == timer then
      if tick then
        tick()
      end
      timer = os.startTimer(0.25)
    end
  end
end

-- The service's own message in an error answer, or nil.
local function message_of(text)
  local data = text and textutils.unserialiseJSON(text)
  if type(data) == "table" and type(data.error) == "table" and type(data.error.message) == "string" then
    return data.error.message
  end
  return nil
end

--- What an answer means. A reply: { content = the blocks to keep, text = what to show, stop = the stop reason, usage = the token counts }.
--- Anything else: { error = one line for the player }.
function assist.answer(code, text)
  if code == nil then
    return { error = "> no connection: " .. tostring(text) .. '. The server\'s CC config may block HTTP or this address.' }
  end
  if code ~= 200 then
    local said = message_of(text)
    if code == 401 then
      return { error = '> key refused (401). Set it again: assist key' }
    elseif code == 429 then
      return { error = "> rate limited (429). Wait a minute, then try again." }
    elseif code == 529 or code == 503 then
      return { error = "> the service is busy (" .. code .. "). Try again shortly." }
    end
    return { error = "> request refused (" .. code .. "): " .. (said or tostring(text):sub(1, 120)) }
  end
  local data = textutils.unserialiseJSON(text)
  if type(data) ~= "table" or type(data.content) ~= "table" then
    return { error = "> the answer could not be read." }
  end
  local parts = {}
  for _, block in ipairs(data.content) do
    if block.type == "text" and type(block.text) == "string" then
      parts[#parts + 1] = block.text
    end
  end
  return { content = data.content, text = table.concat(parts, "\n"), stop = data.stop_reason, usage = data.usage or {} }
end

--- One line of token counts: what was sent (the part read from the cache apart) and what came back. Counts only, no prices: they change.
function assist.usage(usage)
  local sent = (usage.input_tokens or 0) + (usage.cache_creation_input_tokens or 0)
  return string.format("tokens: %d in, %d cached, %d out", sent, usage.cache_read_input_tokens or 0, usage.output_tokens or 0)
end

--- Whether a request was long enough to be billed at the dearer rate, which starts past 100K tokens sent.
function assist.long(usage)
  return (usage.input_tokens or 0) + (usage.cache_creation_input_tokens or 0) + (usage.cache_read_input_tokens or 0) > 100000
end

-- Characters the screen has no glyph for, as the nearest it has.
local NEAREST = {
  [0x2018] = "'", [0x2019] = "'", [0x201C] = '"', [0x201D] = '"', [0x2013] = "-", [0x2014] = "-",
  [0x2026] = "...", [0x2192] = "->", [0x2190] = "<-", [0x2022] = "*", [0x00A0] = " ",
}

--- Text from the service (UTF-8) as the screen shows it: one byte a character, the usual punctuation made plain, anything else "?".
function assist.screen(text)
  if not text:find("[\128-\255]") then
    return text
  end
  local ok, out = pcall(function()
    local parts = {}
    for _, code in utf8.codes(text) do
      parts[#parts + 1] = NEAREST[code] or (code < 256 and string.char(code)) or "?"
    end
    return table.concat(parts)
  end)
  return ok and out or (text:gsub("[\128-\255]", "?"))
end

--- What the player typed (one byte a character) as UTF-8, which the request must be.
function assist.typed(text)
  return (text:gsub("[\128-\255]", function(char)
    return utf8.char(char:byte())
  end))
end

--- A reply cut into lines for the screen: { text, code }, code true inside a ``` fence. The fence lines themselves are left out.
function assist.lines(text)
  local out, code = {}, false
  for line in (assist.screen(text) .. "\n"):gmatch("(.-)\n") do
    if line:match("^%s*```") then
      code = not code
    else
      out[#out + 1] = { text = line, code = code }
    end
  end
  while #out > 0 and out[#out].text == "" do
    out[#out] = nil
  end
  return out
end

--- The conversation saved on this computer, or an empty one.
--- Every token a request was billed for: sent, written to the cache, read from it and the reply. A budget counts these.
function assist.spent(usage)
  return (usage.input_tokens or 0) + (usage.cache_creation_input_tokens or 0) + (usage.cache_read_input_tokens or 0) + (usage.output_tokens or 0)
end

--- A count of tokens, short: 950, 12.3k, 300k, 1.5m.
function assist.tokens(n)
  local function tenths(x)
    return (string.format("%.1f", math.floor(x * 10) / 10):gsub("%.0$", ""))
  end
  if n >= 1000000 then
    return tenths(n / 1000000) .. "m"
  elseif n >= 1000 then
    return tenths(n / 1000) .. "k"
  end
  return tostring(math.floor(n))
end

--- What "assist budget" was given: a number of tokens (300000, 300k, 1.5m), false for "off", or nil for anything else.
function assist.budget(text)
  text = tostring(text or ""):lower()
  if text == "off" then
    return false
  end
  local number, unit = text:match("^(%d+%.?%d*)([km]?)$")
  number = tonumber(number)
  if not number then
    return nil
  end
  local tokens = math.floor(number * (unit == "m" and 1000000 or unit == "k" and 1000 or 1))
  if tokens < 1 then
    return nil
  end
  return tokens
end

--- The conversation kept on this computer, and the tokens it has used so far (0 for one saved before budgets).
function assist.load(path)
  local file = fs.open(path or assist.SESSION, "r")
  if not file then
    return {}, 0
  end
  local text = file.readAll()
  file.close()
  local data = textutils.unserialiseJSON(text)
  if type(data) == "table" and type(data.messages) == "table" then
    return data.messages, tonumber(data.used) or 0
  end
  return {}, 0
end

--- Saves the conversation, whole, so the next "assist" goes on from it.
function assist.save(messages, path, used)
  path = path or assist.SESSION
  if fs.makeDir and fs.getDir then
    fs.makeDir(fs.getDir(path))
  end
  local file = fs.open(path, "w")
  file.write(textutils.serializeJSON({ messages = messages, used = used or 0 }, { unicode_strings = true }))
  file.close()
end

-- The tools the daemon may call, each with what it is for. A path is on this computer; the settings (which hold the key) and the
-- conversation's own folder are never read or written.
local function object(properties, required)
  return { type = "object", properties = properties, required = required }
end
-- A new table each time: CC's JSON writer refuses a table met twice in one request.
local function path()
  return { type = "string", description = "A path on this computer, such as startup.lua or programs/dock.lua." }
end
assist.TOOLS = {
  { name = "list_peripherals", description = "The blocks attached to this computer: each side or modem name, and its peripheral types.",
    input_schema = { type = "object", properties = {} } },
  { name = "read_docs", description = 'One page of the Void Reclaimer reference, by its topic in the index (such as "helm"): every function of a block with its arguments and what it returns.',
    input_schema = object({ topic = { type = "string", description = "The topic, as the index names it." } }, { "topic" }) },
  { name = "list_files", description = "The files and folders in a folder of this computer (folders end in /).",
    input_schema = object({ path = { type = "string", description = 'The folder; "" or / for the top.' } }, { "path" }) },
  { name = "read_file", description = "The text of a file on this computer.", input_schema = object({ path = path() }, { "path" }) },
  { name = "write_file", description = "Saves text as a file on this computer. The player is asked first if the file is there already, or is a startup file.",
    input_schema = object({ path = path(), content = { type = "string", description = "The whole file." } }, { "path", "content" }) },
  { name = "check", description = "Compiles a Lua file on this computer without running it: ok, or the first error with its line.",
    input_schema = object({ path = path() }, { "path" }) },
  { name = "run_program", description = "Runs a shell command on this computer once the player says yes, then gives how it ended, what it printed and what it drew on each monitor.",
    input_schema = object({
      command = { type = "string", description = "The command, as the player would type it, such as dock or goto 10 80 -5." },
      seconds = { type = "integer", description = "How long it may run before it is stopped: 1 to 60; 10 if left out." },
    }, { "command" }) },
}

-- The longest file read_file hands back whole.
assist.READ_LIMIT = 12000
-- How long run_program lets a command run, in seconds: its default and its most.
assist.RUN_SECONDS, assist.RUN_MOST = 10, 60
-- Tool rounds in one turn before the daemon must answer.
assist.ROUNDS = 8

-- A path the tools may not touch: the settings (the key) and the conversation.
local function private(path)
  local name = fs.combine and fs.combine(path, "") or path:gsub("^/+", "")
  return name == ".settings" or name == ".assist" or name:sub(1, 8) == ".assist/"
end

local function lines_in(text)
  local _, count = text:gsub("\n", "")
  return count + ((text ~= "" and text:sub(-1) ~= "\n") and 1 or 0)
end

local run = {}

function run.list_peripherals()
  local names = peripheral.getNames()
  if #names == 0 then
    return "nothing attached"
  end
  table.sort(names)
  local out = {}
  for _, name in ipairs(names) do
    out[#out + 1] = name .. ": " .. table.concat({ peripheral.getType(name) }, ", ")
  end
  return table.concat(out, "\n")
end

function run.read_docs(input)
  local topic = tostring(input.topic or "")
  if not topic:match("^[%w%-]+$") then
    return nil, "no topic " .. topic .. "; the index names each topic"
  end
  local page = slurp("/rom/help/vr/" .. topic .. ".md")
  if not page then
    return nil, "no page " .. topic .. "; the index names each topic"
  end
  return page
end

function run.list_files(input)
  local path = tostring(input.path or "")
  if private(path) or not fs.isDir(path == "" and "/" or path) then
    return nil, "no folder " .. path
  end
  local out = {}
  for _, name in ipairs(fs.list(path)) do
    local full = fs.combine(path, name)
    if not private(full) then
      out[#out + 1] = name .. (fs.isDir(full) and "/" or "")
    end
  end
  return #out == 0 and "empty" or table.concat(out, "\n")
end

function run.read_file(input)
  local path = tostring(input.path or "")
  if private(path) then
    return nil, path .. " is private"
  end
  local text = slurp(path)
  if not text then
    return nil, "no file " .. path
  end
  if #text > assist.READ_LIMIT then
    return text:sub(1, assist.READ_LIMIT) .. string.format("\n(cut at %d of %d characters)", assist.READ_LIMIT, #text)
  end
  return text
end

function run.write_file(input, ask)
  local path, content = tostring(input.path or ""), input.content
  if type(content) ~= "string" then
    return nil, "no content"
  end
  if private(path) then
    return nil, path .. " is private"
  end
  if fs.isReadOnly and fs.isReadOnly(path) then
    return nil, path .. " is read-only"
  end
  local name = fs.getName and fs.getName(path) or path
  local there = fs.exists(path)
  if there or name == "startup" or name == "startup.lua" then
    local what = there and "replace " .. path or "write " .. path .. ", which runs when the computer starts"
    if not ask(string.format("Let the daemon %s (%d lines)? (y/n) ", what, lines_in(content))) then
      return nil, "the player said no"
    end
  end
  local file = fs.open(path, "w")
  if not file then
    return nil, "cannot write " .. path
  end
  file.write(content)
  file.close()
  return string.format("wrote %s (%d lines)", path, lines_in(content))
end

function run.check(input)
  local path = tostring(input.path or "")
  local text = not private(path) and slurp(path)
  if not text then
    return nil, "no file " .. path
  end
  local ok, err = load(text, "@" .. path)
  if ok then
    return "ok: " .. path .. " compiles"
  end
  return nil, tostring(err)
end

-- What a window holds, without the blank lines above and below it or the spaces at the end of a line.
local function shown(win)
  local _, height = win.getSize()
  local out = {}
  for y = 1, height do
    local line = win.getLine(y):gsub("%s+$", "")
    if line ~= "" or #out > 0 then
      out[#out + 1] = line
    end
  end
  while #out > 0 and out[#out] == "" do
    out[#out] = nil
  end
  return table.concat(out, "\n")
end

-- The calls that change what a screen shows, made on the hidden window too.
local MIRRORED = { write = true, blit = true, clear = true, clearLine = true, scroll = true, setCursorPos = true }

-- Copies what a program draws on monitors, attached or over a wired network, onto a hidden window for each, from when it starts.
-- Every call on a wrapped monitor goes through peripheral.call (peripheral.wrap's methods call it by name), so only that is swapped.
-- stop() puts peripheral.call back and gives each monitor drawn on and its window, in the order first drawn on.
local function mirror_monitors(parent)
  local call = peripheral.call
  local windows, order = {}, {}
  local function window_of(name)
    if windows[name] == nil then
      windows[name] = false
      if peripheral.hasType(name, "monitor") then
        local width, height = call(name, "getSize")
        local win = window.create(parent, 1, 1, width, height, false)
        win.setCursorPos(call(name, "getCursorPos"))
        windows[name] = win
        order[#order + 1] = name
      end
    end
    return windows[name]
  end
  peripheral.call = function(name, method, ...)
    local copied = type(name) == "string" and (MIRRORED[method] or method == "setTextScale")
    -- The copy is made before the monitor's first call, so it starts at the monitor's cursor. A copy that fails never stops the
    -- program: the monitor did what it was told.
    local made, win = false, nil
    if copied then
      made, win = pcall(window_of, name)
    end
    win = made and win
    local result = table.pack(call(name, method, ...))
    if win then
      local args = table.pack(...)
      pcall(function()
        if method == "setTextScale" then
          local width, height = call(name, "getSize")
          win.reposition(1, 1, width, height)
        else
          win[method](table.unpack(args, 1, args.n))
        end
      end)
    end
    return table.unpack(result, 1, result.n)
  end
  return function()
    peripheral.call = call
    local out = {}
    for i, name in ipairs(order) do
      out[i] = { name = name, win = windows[name] }
    end
    return out
  end
end

function run.run_program(input, ask)
  local command = tostring(input.command or "")
  if not command:match("%S") then
    return nil, "no command"
  end
  local seconds = math.max(1, math.min(assist.RUN_MOST, math.floor(tonumber(input.seconds) or assist.RUN_SECONDS)))
  if not ask(string.format("Let the daemon run: %s (up to %ds)? (y/n) ", command, seconds)) then
    return nil, "the player said no"
  end
  -- The program draws on the screen as ever, and each call is made on a hidden window of the same size too, which starts blank: what
  -- the program put on the screen is read back from it after.
  local parent = term.current()
  local width, height = parent.getSize()
  local win = window.create(parent, 1, 1, width, height, false)
  win.setCursorPos(parent.getCursorPos())
  local both = {}
  for name, call in pairs(parent) do
    local copy = MIRRORED[name] and win[name]
    if copy then
      both[name] = function(...)
        copy(...)
        return call(...)
      end
    else
      both[name] = call
    end
  end
  local before = term.redirect(both)
  local stop = mirror_monitors(parent)
  local ended, ok = "stopped after " .. seconds .. "s", nil
  local ran, err = pcall(parallel.waitForAny, function()
    ok = shell.run(command)
    ended = ok and "ended" or "ended with an error"
  end, function()
    local timer = os.startTimer(seconds)
    repeat
      local _, id = os.pullEventRaw("timer")
    until id == timer
  end)
  term.redirect(before)
  local monitors = stop()
  if not ran then
    error(err, 0)
  end
  local out = { string.format("%s: %s\n%s", command, ended, shown(win)) }
  for _, monitor in ipairs(monitors) do
    local text = shown(monitor.win)
    out[#out + 1] = string.format("\nmonitor %s:\n%s", monitor.name, text ~= "" and text or "(blank)")
  end
  return table.concat(out, "\n")
end

--- Runs one tool the daemon called: the tool_result block to send back. ask(question) asks the player and is true for a yes.
function assist.use(block, ask)
  local tool = run[block.name]
  local ok, text, err
  if tool then
    ok, text, err = pcall(tool, type(block.input) == "table" and block.input or {}, ask)
    if not ok then
      text, err = nil, tostring(text)
    end
  else
    err = "no tool " .. tostring(block.name)
  end
  local result = { type = "tool_result", tool_use_id = block.id, content = text or err }
  if not text then
    result.is_error = true
  end
  return result
end

--- One log line for a tool call, so the player sees what the daemon does.
function assist.called(block)
  local input = type(block.input) == "table" and block.input or {}
  local what = input.path or input.topic
  return "> " .. tostring(block.name) .. (what and what ~= "" and " " .. tostring(what) or "")
end

--- The tool calls in a reply, in order.
function assist.calls(content)
  local out = {}
  for _, block in ipairs(content or {}) do
    if block.type == "tool_use" then
      out[#out + 1] = block
    end
  end
  return out
end

--- A turn's new message: a user message, or, after a turn cut short in its tool results, a text block added to that last message, as
--- two user messages in a row are refused.
function assist.ask(messages, text)
  local last = messages[#messages]
  if last and last.role == "user" and type(last.content) == "table" then
    local content = {}
    for i, block in ipairs(last.content) do
      content[i] = block
    end
    content[#content + 1] = { type = "text", text = text }
    local out = {}
    for i = 1, #messages - 1 do
      out[i] = messages[i]
    end
    out[#out + 1] = { role = "user", content = content }
    return out
  end
  local out = {}
  for i, message in ipairs(messages) do
    out[i] = message
  end
  out[#out + 1] = { role = "user", content = text }
  return out
end

return assist
