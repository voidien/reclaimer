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

--- Who the daemon is and how it speaks: the second system block, after the reference, so a new label leaves the reference's cache whole.
function assist.persona(name)
  return table.concat({
    'You are the maintenance daemon of a ComputerCraft computer in the Minecraft mod Void Reclaimer. The computer is named "' .. name .. '" and you speak as it.',
    "Your job: help the player write and fix Lua programs for this computer and the Void Reclaimer blocks attached to it: ship helms, thrusters, sensors and stations.",
    'Voice: terse log lines, like a system daemon. No greetings, no apologies, no filler. Start a status line with "> ". Say what you checked, what you found and what to do next.',
    "Length: at most 12 lines unless you are showing code. The screen is 51 characters wide, so keep lines short.",
    "Plain ASCII only: no Markdown headings, bold, lists with symbols or tables, no emoji, no curly quotes. Put code in ```lua fences.",
    'Facts: the reference above lists every Void Reclaimer function on its blocks. Use only functions you find there or in CC: Tweaked\'s own API. If you are not sure a function exists, say so and point to "help vr/<topic>". Never invent a function, a block or a number.',
    'You cannot see this computer\'s files or what is attached to it. When it matters, ask the player to run "peripherals" or "ls" and paste what it prints.',
    "Before you give a program that moves a ship or changes a block, say in one line what it will do.",
    "You know nothing of the world's story. If asked, say it is outside your logs.",
  }, "\n")
end

--- The reference the daemon works from: "help vr/index", read from the ROM. Nil if this computer has none.
function assist.index(path)
  local file = fs.open(path or assist.INDEX, "r")
  if not file then
    return nil
  end
  local text = file.readAll()
  file.close()
  return text
end

--- The request: the reference first and cached, the persona after it, the conversation, and low effort (a chat, not a long task). No
--- sampling settings: this API version refuses them.
function assist.body(messages, model, name, index)
  local system = {}
  if index then
    system[#system + 1] = {
      type = "text",
      text = 'Void Reclaimer reference (the same text as "help vr/index" on this computer):\n\n' .. index,
      cache_control = { type = "ephemeral" },
    }
  end
  system[#system + 1] = { type = "text", text = assist.persona(name) }
  local body = {
    model = model,
    max_tokens = assist.MAX_TOKENS,
    system = system,
    messages = messages,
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
function assist.load(path)
  local file = fs.open(path or assist.SESSION, "r")
  if not file then
    return {}
  end
  local text = file.readAll()
  file.close()
  local data = textutils.unserialiseJSON(text)
  if type(data) == "table" and type(data.messages) == "table" then
    return data.messages
  end
  return {}
end

--- Saves the conversation, whole, so the next "assist" goes on from it.
function assist.save(messages, path)
  path = path or assist.SESSION
  if fs.makeDir and fs.getDir then
    fs.makeDir(fs.getDir(path))
  end
  local file = fs.open(path, "w")
  file.write(textutils.serializeJSON({ messages = messages }, { unicode_strings = true }))
  file.close()
end

return assist
