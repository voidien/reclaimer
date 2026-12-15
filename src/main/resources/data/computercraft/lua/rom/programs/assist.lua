-- assist: talk with this computer's maintenance daemon, a language model that helps write and fix programs for this computer and the blocks
-- on it. Void Reclaimer. It needs the HTTP API and the player's own key (assist key); "help assist" tells what it sends and where.

local assist = require "vr.assist"

settings.define("assist.key", { description = "The key the assist program sends with each request. Anyone who can use this computer can read it.", type = "string" })
settings.define("assist.model", { description = "The model assist talks to: haiku or sonnet.", default = "haiku", type = "string" })
settings.define("assist.url", { description = "Where assist sends its requests.", default = assist.URL, type = "string" })
settings.define("assist.voice", { description = "How the daemon speaks: log (terse log lines) or chat (relaxed sentences).", default = "log", type = "string" })
settings.define("assist.budget", { description = "The most tokens one conversation may use before the daemon stops; unset for no cap.", type = "number" })
settings.define("assist.told", { description = "Whether the player has read what assist sends, and said yes.", default = false, type = "boolean" })

local function colour(c)
  if term.isColour and term.isColour() then
    term.setTextColour(c)
  end
end

local function usage()
  print("assist          talk with this computer's daemon")
  print("assist new      forget the conversation, then talk")
  print("assist key      set or remove your key")
  print("assist model    show or set the model: haiku, sonnet")
  print("assist voice    show or set the voice: log, chat")
  print("assist budget   show or set a token cap: 300k, off")
end

local args = { ... }
local command = args[1]

if command == "key" then
  print("> Paste your Anthropic API key. It is not shown.")
  print("> It stays in this computer's settings: anyone who can use this computer, and the server's admins, can read it.")
  print("> Leave it empty to remove the key.")
  write("key: ")
  local key = read("*")
  if key == "" then
    settings.unset("assist.key")
    print("> key removed.")
  else
    settings.set("assist.key", key)
    print("> key stored.")
  end
  settings.save()
  return
elseif command == "model" then
  local wanted = args[2]
  if wanted == nil then
    print("> model: " .. settings.get("assist.model"))
  elseif assist.model(wanted) then
    settings.set("assist.model", wanted)
    settings.save()
    print("> model: " .. wanted)
  else
    printError('> no model "' .. wanted .. '". Choose haiku or sonnet.')
  end
  return
elseif command == "voice" then
  local wanted = args[2]
  if wanted == nil then
    print("> voice: " .. settings.get("assist.voice"))
  elseif assist.VOICES[wanted] then
    settings.set("assist.voice", wanted)
    settings.save()
    print("> voice: " .. wanted)
  else
    printError('> no voice "' .. wanted .. '". Choose log or chat.')
  end
  return
elseif command == "budget" then
  local wanted = args[2]
  local _, used = assist.load()
  if wanted ~= nil then
    local budget = assist.budget(wanted)
    if budget == nil then
      printError('> no budget "' .. wanted .. '". Give tokens, such as 300k or 1.5m, or off.')
      return
    elseif budget then
      settings.set("assist.budget", budget)
    else
      settings.unset("assist.budget")
    end
    settings.save()
  end
  local budget = settings.get("assist.budget")
  if budget then
    print(string.format("> budget: %s tokens a conversation. %s used.", assist.tokens(budget), assist.tokens(used)))
  else
    print(string.format("> budget: off. %s tokens used in this conversation.", assist.tokens(used)))
  end
  return
elseif command == "new" then
  fs.delete(assist.SESSION)
  print("> conversation forgotten.")
elseif command == "help" then
  usage()
  return
elseif command ~= nil then
  printError('> no command "' .. command .. '".')
  usage()
  return
end

if not http then
  printError("> no HTTP API on this computer. The server's CC config turns it off.")
  return
end
local key = settings.get("assist.key")
if not key or key == "" then
  print('> no key set. Run "assist key" to set one.')
  return
end

if not settings.get("assist.told") then
  print("> Each message sends what you type, this computer's name and the Void Reclaimer reference to " .. settings.get("assist.url") .. ", billed to your key.")
  print("> The conversation is kept on this computer until \"assist new\".")
  write("Go on? (y/n) ")
  local yes = read()
  if yes ~= "y" and yes ~= "yes" then
    print("> nothing sent.")
    return
  end
  settings.set("assist.told", true)
  settings.save()
end

local name = assist.name()
local short = settings.get("assist.model")
local model = assist.model(short) or assist.MODELS.haiku
local url = settings.get("assist.url")
local index = assist.index()
local sheet = assist.sheet()
local messages, used = assist.load()
local budget = settings.get("assist.budget")
local typed = {}

colour(colours.yellow)
print(string.format("[%s] daemon up. model %s. %d earlier messages.", name, short, #messages))
colour(colours.lightGrey)
print('> "exit" leaves. "assist new" forgets.')
if budget then
  print(string.format("> budget: %s of %s tokens used.", assist.tokens(used), assist.tokens(budget)))
end

while true do
  colour(colours.yellow)
  write("> ")
  colour(colours.white)
  local line = read(nil, typed)
  if line == "exit" or line == "quit" then
    break
  end
  if line:match("%S") then
    typed[#typed + 1] = line
    local sending = assist.ask(messages, assist.typed(line))
    local total, last = {}, {}
    for round = 1, assist.ROUNDS do
      colour(colours.lightGrey)
      if budget and used >= budget then
        -- Nothing more is sent. A turn stopped after a tool round is kept, ending in its results, as at the round limit; a new
        -- message that was never sent is not.
        print(string.format('> budget reached: %s of %s tokens. "assist budget" raises it; "assist new" starts over.',
          assist.tokens(used), assist.tokens(budget)))
        if round > 1 then
          messages = sending
          assist.save(messages, nil, used)
        end
        break
      end
      write("[" .. name .. "] ")
      local spin, turn = { "|", "/", "-", "\\" }, 0
      local x, y = term.getCursorPos()
      local code, text = assist.send(assist.body(sending, model, name, index, settings.get("assist.voice"), sheet), key, url, function()
        turn = turn % #spin + 1
        term.setCursorPos(x, y)
        write(spin[turn])
      end)
      term.setCursorPos(x, y)
      write(" ")
      print()

      local answer = assist.answer(code, text)
      if answer.error then
        -- The turn is dropped whole: a conversation kept with a tool call and no result would be refused next time.
        colour(colours.red)
        print(answer.error)
        break
      end
      last = answer.usage
      -- Tokens are counted, and saved, as soon as they are billed: also for a turn that is dropped later.
      used = used + assist.spent(last)
      assist.save(messages, nil, used)
      for _, count in ipairs({ "input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens", "output_tokens" }) do
        total[count] = (total[count] or 0) + (last[count] or 0)
      end
      for _, shown in ipairs(assist.lines(answer.text)) do
        colour(shown.code and colours.lightBlue or colours.white)
        print(shown.text)
      end
      colour(colours.lightGrey)
      if answer.stop == "refusal" then
        print("> request declined.")
        break
      end
      if answer.stop == "max_tokens" then
        print("> reply cut short.")
      end
      sending[#sending + 1] = { role = "assistant", content = answer.content }
      local results = {}
      for _, call in ipairs(assist.calls(answer.content)) do
        colour(colours.lightGrey)
        print(assist.called(call))
        results[#results + 1] = assist.use(call, function(question)
          colour(colours.yellow)
          write(question)
          colour(colours.white)
          local yes = read()
          return yes == "y" or yes == "yes"
        end)
      end
      if #results > 0 then
        sending[#sending + 1] = { role = "user", content = results }
      end
      if #results == 0 or round == assist.ROUNDS then
        messages = sending
        assist.save(messages, nil, used)
        colour(colours.lightGrey)
        if #results > 0 then
          print(string.format('> %d tool rounds in one turn. Say "go on" to let it carry on.', assist.ROUNDS))
        end
        break
      end
    end
    colour(colours.lightGrey)
    if next(total) then
      print(assist.usage(total))
    end
    if assist.long(last) then
      print('> over 100K tokens a request: dearer. "assist new" starts over.')
    end
  end
end
colour(colours.white)
