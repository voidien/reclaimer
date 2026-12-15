-- assist: talk with this computer's maintenance daemon, a language model that helps write and fix programs for this computer and the blocks
-- on it. Void Reclaimer. It needs the HTTP API and the player's own key (assist key); "help assist" tells what it sends and where.

local assist = require "vr.assist"

settings.define("assist.key", { description = "The key the assist program sends with each request. Anyone who can use this computer can read it.", type = "string" })
settings.define("assist.model", { description = "The model assist talks to: haiku or sonnet.", default = "haiku", type = "string" })
settings.define("assist.url", { description = "Where assist sends its requests.", default = assist.URL, type = "string" })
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
local messages = assist.load()
local typed = {}

colour(colours.yellow)
print(string.format("[%s] daemon up. model %s. %d earlier messages.", name, short, #messages))
colour(colours.lightGrey)
print('> "exit" leaves. "assist new" forgets.')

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
    local asked = { role = "user", content = assist.typed(line) }
    local sending = {}
    for i, message in ipairs(messages) do
      sending[i] = message
    end
    sending[#sending + 1] = asked

    colour(colours.lightGrey)
    write("[" .. name .. "] ")
    local spin, turn = { "|", "/", "-", "\\" }, 0
    local x, y = term.getCursorPos()
    local code, text = assist.send(assist.body(sending, model, name, index), key, url, function()
      turn = turn % #spin + 1
      term.setCursorPos(x, y)
      write(spin[turn])
    end)
    term.setCursorPos(x, y)
    write(" ")
    print()

    local answer = assist.answer(code, text)
    if answer.error then
      colour(colours.red)
      print(answer.error)
    else
      for _, shown in ipairs(assist.lines(answer.text)) do
        colour(shown.code and colours.lightBlue or colours.white)
        print(shown.text)
      end
      colour(colours.lightGrey)
      if answer.stop == "refusal" then
        print("> request declined.")
      else
        if answer.stop == "max_tokens" then
          print("> reply cut short.")
        end
        messages = sending
        messages[#messages + 1] = { role = "assistant", content = answer.content }
        assist.save(messages)
      end
      print(assist.usage(answer.usage))
    end
  end
end
colour(colours.white)
