package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

/**
 * The assist program and its module, on CC's own Lua VM ({@link LuaRun}) with CC's real {@code textutils} (its JSON reader and writer, read
 * from CC's jar) and a stand-in {@code http} that keeps the request it is handed and answers from a queue. Nothing reaches a network: these
 * check what would be sent and how each answer is shown.
 */
class AssistProgramTest {
    private static final Path ROOT = root();
    private static final String ROM = "src/main/resources/data/computercraft/lua/rom/";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** {@code text} as a Lua long string that keeps it byte for byte (the newline after the opening bracket is the one Lua drops). */
    private static String longString(String text) {
        String level = "=";
        while (text.contains("]" + level + "]")) {
            level += "=";
        }
        return "[" + level + "[\n" + text + "]" + level + "]";
    }

    /** A file of CC's own ROM, read from CC's jar (build.gradle names it in {@code void_reclaimer.ccJar}). */
    private static String ccLua(String path) throws IOException {
        String jar = System.getProperty("void_reclaimer.ccJar");
        assertNotNull(jar, "build.gradle names CC's jar for the tests");
        try (ZipFile zip = new ZipFile(jar)) {
            ZipEntry entry = zip.getEntry("data/computercraft/lua/rom/" + path);
            assertNotNull(entry, "CC's jar has " + path);
            try (InputStream in = zip.getInputStream(entry)) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
    }

    private static String rom(String path) throws IOException {
        return Files.readString(ROOT.resolve(ROM + path));
    }

    /**
     * CC's textutils (through the small require it loads its own modules with), settings that remember, typed lines from {@code __typed},
     * events from {@code __events} (functions, one a call), an {@code http} that keeps the request in {@code __request} and its body, read
     * back, in {@code __sent}, and {@code require "vr.assist"} loading the ROM's module.
     */
    private static String prelude() throws IOException {
        return LuaRun.VESSEL + """
                __rom = { ["cc.expect"] = %s, ["cc.strings"] = %s }
                function dofile()
                  local loaded, tiny = {}, nil
                  tiny = function(name)
                    if not loaded[name] then
                      loaded[name] = assert(load(__rom[name], "@" .. name, "t", setmetatable({ require = tiny }, { __index = _G })))()
                    end
                    return loaded[name]
                  end
                  return tiny
                end
                local env = setmetatable({}, { __index = _G })
                assert(load(%s, "@textutils", "t", env))()
                textutils = env
                local module = %s
                function require(name) assert(name == "vr.assist", name) return assert(load(module, "@assist"))() end
                __settings, __defaults = {}, {}
                settings = {
                  define = function(name, options) __defaults[name] = options.default end,
                  get = function(name) local value = __settings[name] if value == nil then return __defaults[name] end return value end,
                  set = function(name, value) __settings[name] = value end,
                  unset = function(name) __settings[name] = nil end,
                  save = function() end,
                }
                __typed, __written, __events, __ticks = {}, {}, {}, 0
                function read() local line = table.remove(__typed, 1) if line == nil then error("no more input") end return line end
                function write(text) __written[#__written + 1] = tostring(text) end
                term = { isColour = function() return false end, getCursorPos = function() return 1, 1 end, setCursorPos = function() end,
                  clearLine = function() end, setTextColour = function() end }
                colours = { yellow = 1, white = 2, lightGrey = 3, red = 4, lightBlue = 5 }
                os.getComputerLabel = function() return "Depot Runner" end
                os.getComputerID = function() return 7 end
                os.startTimer = function() __ticks = __ticks + 1 return __ticks end
                os.pullEvent = function()
                  local step = table.remove(__events, 1)
                  if not step then error("no more events") end
                  return step()
                end
                http = { request = function(request)
                  __request = request
                  __sent = textutils.unserialiseJSON(request.body)
                  return true
                end }
                -- The service's answer to the request in hand: a status code and a body.
                function answer(code, body)
                  __events[#__events + 1] = function()
                    local handle = { getResponseCode = function() return code end, readAll = function() return body end, close = function() end }
                    if code == 200 then return "http_success", __request.url, handle end
                    return "http_failure", __request.url, "HTTP " .. code, handle
                  end
                end
                settings.set("assist.key", "sk-test-key")
                settings.set("assist.told", true)
                -- What the tools see: the blocks in __attached (name to its types), and folders made of __files' paths.
                __attached = {}
                peripheral.getNames = function() local out = {} for name in pairs(__attached) do out[#out + 1] = name end return out end
                peripheral.getType = function(name) return table.unpack(__attached[name]) end
                local function clean(path) return ((path:gsub("^/+", "")):gsub("/+$", "")) end
                fs.combine = function(a, b) return clean(clean(a) .. "/" .. clean(b)) end
                fs.getName = function(path) return clean(path):match("([^/]*)$") end
                fs.isReadOnly = function(path) return clean(path):sub(1, 3) == "rom" end
                local open = fs.open
                fs.open = function(path, mode) return open(clean(path), mode) end
                local exists = fs.exists
                fs.exists = function(path) return exists(clean(path)) end
                fs.delete = function(path) __files[clean(path)] = nil end
                fs.isDir = function(path)
                  path = clean(path)
                  if path == "" then return true end
                  for name in pairs(__files) do if clean(name):sub(1, #path + 1) == path .. "/" then return true end end
                  return false
                end
                fs.list = function(path)
                  path = clean(path)
                  local seen, out = {}, {}
                  for name in pairs(__files) do
                    name = clean(name)
                    local rest = path == "" and name or (name:sub(1, #path + 1) == path .. "/" and name:sub(#path + 2))
                    local first = rest and rest:match("^[^/]+")
                    if first and not seen[first] then seen[first] = true out[#out + 1] = first end
                  end
                  table.sort(out)
                  return out
                end
                -- A reply that calls one tool.
                function toolReply(id, name, input)
                  return '{"content":[{"type":"tool_use","id":"' .. id .. '","name":"' .. name .. '","input":' .. input
                    .. '}],"stop_reason":"tool_use","usage":{"input_tokens":10,"output_tokens":5}}'
                end
                """.formatted(longString(ccLua("modules/main/cc/expect.lua")), longString(ccLua("modules/main/cc/strings.lua")),
                longString(ccLua("apis/textutils.lua")), longString(rom("modules/main/vr/assist.lua")));
    }

    /** Runs the assist program with {@code args} after {@code setup}, then {@code after}, which can read what it left behind. */
    private static LuaRun.Result assist(String setup, String after, String... args) throws IOException {
        String program = "local program = assert(load(" + longString(rom("programs/assist.lua")) + ", \"@assist.lua\"))\n" + setup + "\nprogram(...)\n" + after;
        return LuaRun.run(prelude(), "driver.lua", program, args);
    }

    private static final String REPLY = """
            {"id":"msg_1","type":"message","role":"assistant","model":"claude-haiku-5-5",
             "content":[{"type":"thinking","thinking":"","signature":"sig-1"},
                        {"type":"text","text":"> TASK: hold heading.\\n```lua\\nprint(1)\\n```\\nDone \\u2014 ok\\n"}],
             "stop_reason":"end_turn","stop_sequence":null,
             "usage":{"input_tokens":50,"cache_creation_input_tokens":9000,"cache_read_input_tokens":0,"output_tokens":20}}
            """;

    private static final String HEADER = "[Depot Runner] daemon up. model haiku. 0 earlier messages.";
    private static final String HINT = "> \"exit\" leaves. \"assist new\" forgets.";

    @Test
    void oneMessageSendsTheReferenceCachedThePersonaTheMessageAndLowEffortAndShowsTheReply() throws IOException {
        LuaRun.Result result = assist("""
                __files["rom/help/vr/index.md"] = "INDEX TEXT"
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(REPLY)), """
                local s = __sent
                print("url", __request.url, __request.method, __request.timeout)
                print("headers", __request.headers["x-api-key"], __request.headers["anthropic-version"], __request.headers["content-type"],
                  tostring(__request.headers["anthropic-beta"]))
                print("model", s.model, s.max_tokens, s.output_config.effort, s.cache_control.type, tostring(s.fallbacks))
                print("sampling", tostring(s.temperature), tostring(s.top_p), tostring(s.top_k))
                print("system", #s.system, s.system[1].text:find("INDEX TEXT", 1, true) ~= nil, s.system[1].cache_control.type,
                  tostring(s.system[2].cache_control), s.system[2].text:find('named "Depot Runner"', 1, true) ~= nil)
                print("messages", #s.messages, s.messages[1].role, s.messages[1].content)
                """);
        assertNull(result.error());
        assertEquals(List.of(HEADER, HINT, "", "> TASK: hold heading.", "print(1)", "Done - ok", "tokens: 9050 in, 0 cached, 20 out",
                "url\thttps://api.anthropic.com/v1/messages\tPOST\t120",
                "headers\tsk-test-key\t2026-10-21\tapplication/json\tnil",
                "model\tclaude-haiku-5-5\t4096\tlow\tephemeral\tnil",
                "sampling\tnil\tnil\tnil",
                "system\t2\ttrue\tephemeral\tnil\ttrue",
                "messages\t1\tuser\thello"), result.out());
    }

    @Test
    void theReplyIsSavedWholeAndTheNextRunSendsItBackUnchangedBeforeTheNewMessage() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(REPLY)), """
                local saved = textutils.unserialiseJSON(__files[".assist/session.json"]).messages
                print("saved", #saved, saved[2].role, saved[2].content[1].type, saved[2].content[1].signature, saved[2].content[1].thinking == "")
                __typed = { "again", "exit" }
                answer(200, %s)
                __out = {}
                program()
                local m = __sent.messages
                print("sent", #m, m[1].content, m[2].content[1].signature, m[2].content[2].text:sub(1, 21), m[3].content)
                """.formatted(longString(REPLY)));
        assertNull(result.error());
        assertTrue(result.out().contains("[Depot Runner] daemon up. model haiku. 2 earlier messages."), result.out().toString());
        assertEquals("sent\t3\thello\tsig-1\t> TASK: hold heading.\tagain", result.out().get(result.out().size() - 1));
    }

    @Test
    void savedFromTheFirstRunTheThinkingBlockKeepsItsSignature() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(REPLY)), """
                local saved = textutils.unserialiseJSON(__files[".assist/session.json"]).messages
                print(#saved, saved[1].content, saved[2].role, saved[2].content[1].signature)
                """);
        assertNull(result.error());
        assertEquals("2\thello\tassistant\tsig-1", result.out().get(result.out().size() - 1));
    }

    @Test
    void withNoKeyNothingIsSentAndThePlayerIsToldHowToSetOne() throws IOException {
        LuaRun.Result result = assist("settings.unset(\"assist.key\")", "print(tostring(__request))");
        assertNull(result.error());
        assertEquals(List.of("> no key set. Run \"assist key\" to set one.", "nil"), result.out());
    }

    @Test
    void withNoHttpApiItSaysSoAndSendsNothing() throws IOException {
        LuaRun.Result result = assist("http = nil", "print(tostring(__request))");
        assertNull(result.error());
        assertEquals(List.of("ERR: > no HTTP API on this computer. The server's CC config turns it off.", "nil"), result.out());
    }

    @Test
    void theFirstTimeItSaysWhatItSendsAndANoSendsNothing() throws IOException {
        LuaRun.Result result = assist("""
                settings.set("assist.told", false)
                __typed = { "n" }
                """, "print(tostring(__request), tostring(settings.get(\"assist.told\")))");
        assertNull(result.error());
        assertTrue(result.out().get(0).contains("what you type, this computer's name and the Void Reclaimer reference to https://api.anthropic.com/v1/messages"),
                result.out().toString());
        assertEquals(List.of("> nothing sent.", "nil\tfalse"), result.out().subList(2, 4));
    }

    @Test
    void aYesIsRememberedAndTheMessageGoesOut() throws IOException {
        LuaRun.Result result = assist("""
                settings.set("assist.told", false)
                __typed = { "y", "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(REPLY)), "print(__sent.messages[1].content, tostring(settings.get(\"assist.told\")))");
        assertNull(result.error());
        assertEquals("hello\ttrue", result.out().get(result.out().size() - 1));
    }

    @Test
    void aRefusedKeySaysToSetItAgainAndKeepsNothing() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "hello", "exit" }
                answer(401, '{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}')
                """, "print(tostring(__files[\"/.assist/session.json\"]))");
        assertNull(result.error());
        assertEquals(List.of(HEADER, HINT, "", "> key refused (401). Set it again: assist key", "nil"), result.out());
    }

    @Test
    void eachErrorAnswerGetsItsOwnLine() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "a", "b", "c", "d", "exit" }
                answer(429, '{"type":"error","error":{"type":"rate_limit_error","message":"slow down"}}')
                answer(529, '{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}')
                answer(400, '{"type":"error","error":{"type":"invalid_request_error","message":"messages: bad turn"}}')
                __events[#__events + 1] = function() return "http_failure", __request.url, "Could not connect" end
                """, "");
        assertNull(result.error());
        assertEquals(List.of("> rate limited (429). Wait a minute, then try again.", "> the service is busy (529). Try again shortly.",
                "> request refused (400): messages: bad turn",
                "> no connection: Could not connect. The server's CC config may block HTTP or this address."),
                result.out().stream().filter(line -> line.startsWith("> ") && !line.equals(HINT)).toList());
    }

    @Test
    void aDeclinedRequestSaysSoAndIsNotKept() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "hello", "exit" }
                answer(200, '{"content":[],"stop_reason":"refusal","usage":{"input_tokens":5,"output_tokens":0}}')
                """, "print(tostring(__files[\"/.assist/session.json\"]))");
        assertNull(result.error());
        assertEquals(List.of(HEADER, HINT, "", "> request declined.", "tokens: 5 in, 0 cached, 0 out", "nil"), result.out());
    }

    @Test
    void sonnetSendsItsIdAndAsksTheServiceToRetryADeclinedRequestElsewhere() throws IOException {
        LuaRun.Result result = assist("""
                settings.set("assist.model", "sonnet")
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(REPLY)), "print(__sent.model, __sent.fallbacks, __request.headers[\"anthropic-beta\"])");
        assertNull(result.error());
        assertEquals("claude-sonnet-5-5\tdefault\tserver-side-fallback-2026-07-01", result.out().get(result.out().size() - 1));
    }

    /** What the system blocks of the request were: per block, its start, whether it is cached and whether it holds the real CC sheet. */
    private static final String SYSTEM_BLOCKS = """
            for i, block in ipairs(__sent.system) do
              print(i, block.text:sub(1, 20), tostring(block.cache_control and block.cache_control.type), block.text:find("## peripheral", 1, true) ~= nil)
            end
            """;

    @Test
    void haikuGetsTheCcSheetCachedAfterTheReferenceAndBeforeThePersona() throws IOException {
        LuaRun.Result result = assist("""
                __files["rom/help/vr/index.md"] = "INDEX TEXT"
                __files["rom/help/vr/cc-api.md"] = %s
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(rom("help/vr/cc-api.md")), longString(REPLY)), SYSTEM_BLOCKS);
        assertNull(result.error());
        List<String> out = result.out();
        assertEquals(List.of("1\tVoid Reclaimer refer\tephemeral\tfalse", "2\tCC: Tweaked API in s\tephemeral\ttrue",
                "3\tYou are the maintena\tnil\tfalse"), out.subList(out.size() - 3, out.size()));
    }

    @Test
    void sonnetGetsNoCcSheetEvenWhenTheComputerHasOne() throws IOException {
        LuaRun.Result result = assist("""
                settings.set("assist.model", "sonnet")
                __files["rom/help/vr/index.md"] = "INDEX TEXT"
                __files["rom/help/vr/cc-api.md"] = %s
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(rom("help/vr/cc-api.md")), longString(REPLY)), SYSTEM_BLOCKS);
        assertNull(result.error());
        List<String> out = result.out();
        assertEquals(List.of("1\tVoid Reclaimer refer\tephemeral\tfalse", "2\tYou are the maintena\tnil\tfalse"),
                out.subList(out.size() - 2, out.size()));
    }

    @Test
    void haikuWithNoCcSheetOnTheComputerSendsTheReferenceAndPersonaAsBefore() throws IOException {
        LuaRun.Result result = assist("""
                __files["rom/help/vr/index.md"] = "INDEX TEXT"
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(REPLY)), SYSTEM_BLOCKS);
        assertNull(result.error());
        List<String> out = result.out();
        assertEquals(List.of("Done - ok", "tokens: 9050 in, 0 cached, 20 out", "1\tVoid Reclaimer refer\tephemeral\tfalse",
                "2\tYou are the maintena\tnil\tfalse"), out.subList(out.size() - 4, out.size()));
    }

    @Test
    void theRealReferenceIsSentAndAnUnlabelledComputerIsAUnit() throws IOException {
        LuaRun.Result result = assist("""
                __files["rom/help/vr/index.md"] = %s
                os.getComputerLabel = function() return nil end
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(rom("help/vr/index.md")), longString(REPLY)), """
                print(__sent.system[1].text:find("# Void Reclaimer: CC functions", 1, true) ~= nil, __sent.system[2].text:find('named "unit 7"', 1, true) ~= nil)
                """);
        assertNull(result.error());
        assertEquals("[unit 7] daemon up. model haiku. 0 earlier messages.", result.out().get(0));
        assertEquals("true\ttrue", result.out().get(result.out().size() - 1));
    }

    @Test
    void theWaitIgnoresOtherAddressesAndSpinsOnItsTimer() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "hello", "exit" }
                __events[#__events + 1] = function() return "http_success", "https://elsewhere.example/", {} end
                __events[#__events + 1] = function() return "timer", 1 end
                __events[#__events + 1] = function() return "timer", 99 end
                answer(200, %s)
                """.formatted(longString(REPLY)), "print(table.concat(__written, \"\"))");
        assertNull(result.error());
        assertEquals("> [Depot Runner] | > ", result.out().get(result.out().size() - 1), "one turn of the spinner for its own timer, none for another");
    }

    @Test
    void whatThePlayerTypesGoesOutAsUtf8AndTheReplyComesBackInTheScreensCharacters() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "caf\\233", "exit" }
                answer(200, '{"content":[{"type":"text","text":"\\\\u2018ok\\\\u2019 \\\\u00e9 \\\\u4e2d"}],"stop_reason":"end_turn","usage":{}}')
                """, """
                local sent = __request.body:match('"content":"(caf[^"]*)"')
                print(sent, #__sent.messages[1].content)
                local shown = __out[4]
                print(shown:byte(1), shown:byte(6), #shown)
                """);
        assertNull(result.error());
        assertEquals(List.of("caf\\u00E9\t5", "39\t233\t8"), result.out().subList(result.out().size() - 2, result.out().size()),
                "é goes out as one UTF-8 character; curly quotes come back plain, é as the screen's own byte, a character it lacks as ?");
    }

    @Test
    void keyStoresOrRemovesTheKeyAndNeverShowsIt() throws IOException {
        LuaRun.Result stored = assist("__typed = { \"sk-new-secret\" }", "print(settings.get(\"assist.key\"))", "key");
        assertNull(stored.error());
        assertEquals("> key stored.", stored.out().get(3));
        assertTrue(stored.out().subList(0, 4).stream().noneMatch(line -> line.contains("sk-new-secret")), stored.out().toString());
        assertEquals("sk-new-secret", stored.out().get(4));
        LuaRun.Result removed = assist("__typed = { \"\" }", "print(tostring(settings.get(\"assist.key\")))", "key");
        assertEquals(List.of("> key removed.", "nil"), removed.out().subList(3, 5));
    }

    @Test
    void modelShowsOrSetsTheModelAndRefusesAnyOther() throws IOException {
        assertEquals(List.of("> model: haiku"), assist("", "", "model").out());
        assertEquals(List.of("> model: sonnet", "sonnet"), assist("", "print(settings.get(\"assist.model\"))", "model", "sonnet").out());
        assertEquals(List.of("ERR: > no model \"gpt\". Choose haiku or sonnet.", "haiku"),
                assist("", "print(settings.get(\"assist.model\"))", "model", "gpt").out());
    }

    /**
     * The reference and, for Haiku, the CC sheet go out cached on every request, so their size is a cost a player pays each time. Caps a
     * third or so over today's (37,175 and 5,936 characters on 2026-12-15, about 9K and 1.5K tokens): a page that pushes past one is a
     * choice to make on purpose, by raising the cap here and saying so in the PR's note, not something the bill shows first.
     */
    @Test
    void theCachedPrefixStaysUnderItsCaps() throws IOException {
        int index = rom("help/vr/index.md").length(), sheet = rom("help/vr/cc-api.md").length();
        assertTrue(index <= 48_000, "help vr/index is " + index + " characters, over its 48,000 cap: trim it, or raise the cap on purpose");
        assertTrue(sheet <= 8_000, "help vr/cc-api is " + sheet + " characters, over its 8,000 cap: trim it, or raise the cap on purpose");
    }

    @Test
    void voiceShowsOrSetsTheVoiceAndRefusesAnyOther() throws IOException {
        assertEquals(List.of("> voice: log"), assist("", "", "voice").out());
        assertEquals(List.of("> voice: chat", "chat"), assist("", "print(settings.get(\"assist.voice\"))", "voice", "chat").out());
        assertEquals(List.of("ERR: > no voice \"pirate\". Choose log or chat.", "log"),
                assist("", "print(settings.get(\"assist.voice\"))", "voice", "pirate").out());
    }

    @Test
    void theChatVoiceChangesOnlyTheVoiceLineOfThePersona() throws IOException {
        String sent = """
                local s = __sent
                local persona = s.system[#s.system].text
                print(persona:find("terse log lines", 1, true) ~= nil, persona:find("relaxed and friendly", 1, true) ~= nil,
                  s.output_config.effort, #s.system)
                __persona = persona
                """;
        LuaRun.Result log = assist("__typed = { \"hello\", \"exit\" }\nanswer(200, %s)".formatted(longString(REPLY)), sent + "print(__persona)");
        LuaRun.Result chat = assist("settings.set(\"assist.voice\", \"chat\")\n__typed = { \"hello\", \"exit\" }\nanswer(200, %s)".formatted(longString(REPLY)),
                sent + "print(__persona)");
        assertNull(log.error());
        assertNull(chat.error());
        List<String> logOut = log.out(), chatOut = chat.out();
        int logAt = logOut.indexOf("true\tfalse\tlow\t1"), chatAt = chatOut.indexOf("false\ttrue\tlow\t1");
        assertTrue(logAt >= 0, "the log voice by default, low effort: " + logOut);
        assertTrue(chatAt >= 0, "the chat voice once set, still low effort: " + chatOut);
        List<String> logPersona = List.of(logOut.get(logAt + 1).split("\n")), chatPersona = List.of(chatOut.get(chatAt + 1).split("\n"));
        assertTrue(logPersona.size() > 5, "the whole persona, line by line: " + logPersona);
        assertEquals(logPersona.size(), chatPersona.size());
        int differ = 0;
        for (int i = 0; i < logPersona.size(); i++) {
            if (!logPersona.get(i).equals(chatPersona.get(i))) {
                differ++;
            }
        }
        assertEquals(1, differ, "only the voice line differs: still the daemon, the same rules and tools");
    }

    @Test
    void aBudgetIsReadAsTokensAndShownShort() throws IOException {
        LuaRun.Result result = LuaRun.run(prelude(), "budget.lua", """
                local assist = require "vr.assist"
                local out = {}
                for _, text in ipairs({ "300k", "1.5m", "300000", "12.5K", "OFF", "0", "-5", "abc", "3x", "" }) do
                  out[#out + 1] = tostring(assist.budget(text))
                end
                print(table.concat(out, " "))
                print(assist.tokens(950), assist.tokens(12345), assist.tokens(300000), assist.tokens(1500000), assist.tokens(1000))
                print(assist.spent({ input_tokens = 1, cache_creation_input_tokens = 20, cache_read_input_tokens = 300, output_tokens = 4000 }), assist.spent({}))
                """);
        assertNull(result.error());
        assertEquals(List.of("300000 1500000 300000 12500 false nil nil nil nil nil", "950\t12.3k\t300k\t1.5m\t1k", "4321\t0"), result.out());
    }

    @Test
    void budgetShowsOrSetsTheCapAndRefusesAnythingElse() throws IOException {
        assertEquals(List.of("> budget: off. 0 tokens used in this conversation."), assist("", "", "budget").out());
        assertEquals(List.of("> budget: 300k tokens a conversation. 12.3k used.", "300000"), assist("""
                __files[".assist/session.json"] = '{"messages":[],"used":12345}'
                """, "print(settings.get(\"assist.budget\"))", "budget", "300k").out());
        assertEquals(List.of("ERR: > no budget \"lots\". Give tokens, such as 300k or 1.5m, or off.", "5000"),
                assist("settings.set(\"assist.budget\", 5000)", "print(settings.get(\"assist.budget\"))", "budget", "lots").out());
        assertEquals(List.of("> budget: off. 0 tokens used in this conversation.", "nil"),
                assist("settings.set(\"assist.budget\", 5000)", "print(tostring(settings.get(\"assist.budget\")))", "budget", "off").out());
        assertEquals(List.of("> budget: off. 0 tokens used in this conversation."), assist("""
                __files[".assist/session.json"] = '{"messages":[{"role":"user","content":"old"}]}'
                """, "", "budget").out(), "a conversation saved before budgets has used none");
    }

    @Test
    void onceTheBudgetIsReachedNothingMoreIsSentAndTheMessageIsNotKept() throws IOException {
        LuaRun.Result result = assist("""
                settings.set("assist.budget", 9000)
                __typed = { "hello", "again", "exit" }
                answer(200, %s)
                """.formatted(longString(REPLY)), """
                local saved = textutils.unserialiseJSON(__files[".assist/session.json"])
                print("saved", #saved.messages, saved.used, #__sent.messages)
                """);
        assertNull(result.error());
        assertEquals(List.of(HEADER, HINT, "> budget: 0 of 9k tokens used.", "", "> TASK: hold heading.", "print(1)", "Done - ok",
                "tokens: 9050 in, 0 cached, 20 out",
                "> budget reached: 9k of 9k tokens. \"assist budget\" raises it; \"assist new\" starts over.", "saved\t2\t9070\t1"),
                result.out(), "the first turn is billed 9,070 tokens (9k, short), so the second message is never sent nor kept");
    }

    @Test
    void theBudgetStopsATurnBetweenToolRoundsAndKeepsItLikeTheRoundLimit() throws IOException {
        LuaRun.Result result = assist("""
                settings.set("assist.budget", 10)
                __attached = { back = { "void_reclaimer:helm" } }
                __typed = { "what is attached?", "exit" }
                answer(200, toolReply("t1", "list_peripherals", "{}"))
                """, """
                local saved = textutils.unserialiseJSON(__files[".assist/session.json"])
                print("saved", #saved.messages, saved.messages[3].content[1].type, saved.used)
                """);
        assertNull(result.error());
        List<String> out = result.out();
        assertTrue(out.contains("> budget reached: 15 of 10 tokens. \"assist budget\" raises it; \"assist new\" starts over."), out.toString());
        assertEquals("saved\t3\ttool_result\t15", out.get(out.size() - 1), "the turn ends in its tool results, as at the round limit");
    }

    @Test
    void newForgetsTheConversationThenTalks() throws IOException {
        LuaRun.Result result = assist("""
                __files[".assist/session.json"] = '{"messages":[{"role":"user","content":"old"}]}'
                __typed = { "exit" }
                """, "print(tostring(__files[\"/.assist/session.json\"]))", "new");
        assertNull(result.error());
        assertEquals(List.of("> conversation forgotten.", HEADER, HINT, "nil"), result.out());
    }

    @Test
    void codeFencesAreLeftOutAndTheirLinesMarked() throws IOException {
        LuaRun.Result result = LuaRun.run(prelude(), "lines.lua", """
                local assist = require "vr.assist"
                for _, line in ipairs(assist.lines("> one\\n```lua\\nx = 1\\n```\\ntwo\\n\\n")) do print(line.text, line.code) end
                """);
        assertNull(result.error());
        assertEquals(List.of("> one\tfalse", "x = 1\ttrue", "two\tfalse"), result.out());
    }

    @Test
    void thePersonaKeepsTheDaemonToFactsFromTheReferenceAndOutOfTheStory() throws IOException {
        String persona = rom("modules/main/vr/assist.lua");
        assertTrue(persona.contains("Never invent a function, a block or a number."));
        assertTrue(persona.contains("You know nothing of the world's story."));
        assertTrue(persona.contains("at most 12 lines"));
    }

    /** Runs {@code assist.use} on a tool call given as JSON, with a player who answers {@code yes}, and prints the result's text and whether it is an error. */
    private static LuaRun.Result use(String setup, String call, boolean yes) throws IOException {
        return use(setup, call, yes, "");
    }

    /** The same, then the Lua {@code after}. */
    private static LuaRun.Result use(String setup, String call, boolean yes, String after) throws IOException {
        return LuaRun.run(prelude(), "use.lua", setup + """
                local assist = require "vr.assist"
                local result = assist.use(textutils.unserialiseJSON(%s), function(question) print("ASK " .. question) return %s end)
                print(result.tool_use_id, result.content, tostring(result.is_error))
                """.formatted(longString(call), yes) + after);
    }

    private static String last(LuaRun.Result result) {
        assertNull(result.error());
        return result.out().get(result.out().size() - 1);
    }

    @Test
    void aToolCallIsRunShownAndAnsweredAndTheTurnIsKeptOnceItEnds() throws IOException {
        LuaRun.Result result = assist("""
                __attached = { back = { "void_reclaimer:helm" }, top = { "modem", "peripheral_hub" } }
                __typed = { "what is attached?", "exit" }
                answer(200, toolReply("t1", "list_peripherals", "{}"))
                answer(200, '{"content":[{"type":"text","text":"> Helm on back."}],"stop_reason":"end_turn","usage":{"input_tokens":30,"cache_read_input_tokens":9000,"output_tokens":6}}')
                """, """
                local m = __sent.messages
                print(#m, m[2].role, m[2].content[1].type, m[3].role, m[3].content[1].type, m[3].content[1].tool_use_id, m[3].content[1].content)
                local saved = textutils.unserialiseJSON(__files[".assist/session.json"]).messages
                print("saved", #saved, saved[4].content[1].text)
                """);
        assertNull(result.error());
        assertEquals(List.of(HEADER, HINT, "", "> list_peripherals", "", "> Helm on back.", "tokens: 40 in, 9000 cached, 11 out",
                "3\tassistant\ttool_use\tuser\ttool_result\tt1\tback: void_reclaimer:helm\ntop: modem, peripheral_hub", "saved\t4\t> Helm on back."),
                result.out());
    }

    @Test
    void everyToolIsOfferedAndTheOneWithNoArgumentsHasAnEmptyObject() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "hello", "exit" }
                answer(200, %s)
                """.formatted(longString(REPLY)), """
                local names = {}
                for _, tool in ipairs(__sent.tools) do names[#names + 1] = tool.name .. ":" .. tool.input_schema.type end
                print(table.concat(names, " "), __request.body:find('"properties":{}', 1, true) ~= nil)
                """);
        assertEquals("list_peripherals:object read_docs:object list_files:object read_file:object write_file:object check:object run_program:object\ttrue", last(result));
    }

    @Test
    void aFailedRequestInTheMiddleOfATurnDropsTheTurnWhole() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "hello", "exit" }
                answer(200, toolReply("t1", "list_peripherals", "{}"))
                answer(529, '{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}')
                """, "print(tostring(__files[\".assist/session.json\"]))");
        assertEquals("{\"messages\":{},\"used\":15}", last(result), "no message of the turn is kept, only the tokens its first round was billed");
        assertTrue(result.out().contains("> the service is busy (529). Try again shortly."), result.out().toString());
    }

    @Test
    void afterEightToolRoundsTheTurnIsKeptAndTheNextMessageJoinsItsResults() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "loop", "go on", "exit" }
                for i = 1, 8 do answer(200, toolReply("t" .. i, "list_peripherals", "{}")) end
                answer(200, %s)
                """.formatted(longString(REPLY)), """
                local m = __sent.messages
                local lastUser = m[#m]
                print(#m, lastUser.role, lastUser.content[1].type, lastUser.content[1].tool_use_id, lastUser.content[2].type, lastUser.content[2].text)
                """);
        assertTrue(result.out().contains("> 8 tool rounds in one turn. Say \"go on\" to let it carry on."), result.out().toString());
        assertEquals("17\tuser\ttool_result\tt8\ttext\tgo on", last(result), "1 asked, 8 calls and 8 results, the last results with the new words");
    }

    @Test
    void writeFileWritesANewFileWithoutAskingAndSaysHowLong() throws IOException {
        LuaRun.Result result = use("", "{\"type\":\"tool_use\",\"id\":\"w1\",\"name\":\"write_file\",\"input\":{\"path\":\"dock2.lua\",\"content\":\"a = 1\\nprint(a)\\n\"}}", true);
        assertEquals(List.of("w1\twrote dock2.lua (2 lines)\tnil"), result.out());
        assertEquals("a = 1\nprint(a)\n", LuaRun.run(prelude(), "w.lua", """
                local assist = require "vr.assist"
                assist.use({ type = "tool_use", id = "w", name = "write_file", input = { path = "dock2.lua", content = "a = 1\\nprint(a)\\n" } }, function() return false end)
                print(__files["dock2.lua"])
                """).out().get(0));
    }

    @Test
    void writeFileAsksBeforeItReplacesAFileOrWritesAStartupFileAndANoLeavesItAlone() throws IOException {
        String replace = "{\"id\":\"w2\",\"name\":\"write_file\",\"input\":{\"path\":\"go.lua\",\"content\":\"new\"}}";
        LuaRun.Result no = use("__files[\"go.lua\"] = \"old\"\n", replace, false, "print(__files[\"go.lua\"])");
        assertNull(no.error());
        assertEquals(List.of("ASK Let the daemon replace go.lua (1 lines)? (y/n) ", "w2\tthe player said no\ttrue", "old"), no.out());
        LuaRun.Result yes = use("__files[\"go.lua\"] = \"old\"\n", replace, true, "print(__files[\"go.lua\"])");
        assertNull(yes.error());
        assertEquals(List.of("w2\twrote go.lua (1 lines)\tnil", "new"), yes.out().subList(1, 3));
        LuaRun.Result startup = use("", "{\"id\":\"w3\",\"name\":\"write_file\",\"input\":{\"path\":\"startup.lua\",\"content\":\"x\"}}", false);
        assertEquals(List.of("ASK Let the daemon write startup.lua, which runs when the computer starts (1 lines)? (y/n) ", "w3\tthe player said no\ttrue"), startup.out());
    }

    @Test
    void theSettingsAndTheConversationAreOutOfTheToolsReach() throws IOException {
        String setup = "__files[\".settings\"] = \"key\" __files[\".assist/session.json\"] = \"{}\" __files[\"go.lua\"] = \"x\"\n";
        assertEquals("r\t/.settings is private\ttrue", last(use(setup, "{\"id\":\"r\",\"name\":\"read_file\",\"input\":{\"path\":\"/.settings\"}}", true)));
        assertEquals("r\t.assist/session.json is private\ttrue", last(use(setup, "{\"id\":\"r\",\"name\":\"read_file\",\"input\":{\"path\":\".assist/session.json\"}}", true)));
        assertEquals("w\t/.assist/x is private\ttrue", last(use(setup, "{\"id\":\"w\",\"name\":\"write_file\",\"input\":{\"path\":\"/.assist/x\",\"content\":\"y\"}}", true)));
        assertEquals("c\tno file .settings\ttrue", last(use(setup, "{\"id\":\"c\",\"name\":\"check\",\"input\":{\"path\":\".settings\"}}", true)));
        assertEquals("l\tgo.lua\tnil", last(use(setup, "{\"id\":\"l\",\"name\":\"list_files\",\"input\":{\"path\":\"\"}}", true)));
        assertEquals("l\tno folder .assist\ttrue", last(use(setup, "{\"id\":\"l\",\"name\":\"list_files\",\"input\":{\"path\":\".assist\"}}", true)));
    }

    @Test
    void checkCompilesWithoutRunningAndNamesTheLineOfAnError() throws IOException {
        String setup = "__files[\"good.lua\"] = \"error('ran')\" __files[\"bad.lua\"] = \"x = 1\\nif then\"\n";
        assertEquals("c\tok: good.lua compiles\tnil", last(use(setup, "{\"id\":\"c\",\"name\":\"check\",\"input\":{\"path\":\"good.lua\"}}", true)));
        String bad = last(use(setup, "{\"id\":\"c\",\"name\":\"check\",\"input\":{\"path\":\"bad.lua\"}}", true));
        assertTrue(bad.startsWith("c\tbad.lua:2:") && bad.endsWith("\ttrue"), bad);
    }

    @Test
    void readDocsReadsOnePageOfTheReferenceByItsTopicAndNoOtherPath() throws IOException {
        String setup = "__files[\"rom/help/vr/helm.md\"] = \"# Helm\"\n";
        assertEquals("d\t# Helm\tnil", last(use(setup, "{\"id\":\"d\",\"name\":\"read_docs\",\"input\":{\"topic\":\"helm\"}}", true)));
        assertEquals("d\tno page nope; the index names each topic\ttrue", last(use(setup, "{\"id\":\"d\",\"name\":\"read_docs\",\"input\":{\"topic\":\"nope\"}}", true)));
        assertEquals("d\tno topic ../../.settings; the index names each topic\ttrue",
                last(use(setup, "{\"id\":\"d\",\"name\":\"read_docs\",\"input\":{\"topic\":\"../../.settings\"}}", true)));
    }

    @Test
    void readFileCutsALongFileAndSaysWhere() throws IOException {
        LuaRun.Result result = LuaRun.run(prelude(), "r.lua", """
                __files["big.lua"] = string.rep("x", 12005)
                local assist = require "vr.assist"
                local result = assist.use({ id = "r", name = "read_file", input = { path = "big.lua" } }, function() return true end)
                print(#result.content:match("^x*"), result.content:match("[^x]*$"))
                """);
        assertEquals("12000\t\n(cut at 12000 of 12005 characters)", last(result));
    }

    @Test
    void anUnknownToolIsAnErrorTheModelReads() throws IOException {
        assertEquals("u\tno tool fly_ship\ttrue", last(use("", "{\"id\":\"u\",\"name\":\"fly_ship\",\"input\":{}}", true)));
    }

    @Test
    void aRequestPast100KTokensSaysItCostsMore() throws IOException {
        LuaRun.Result result = assist("""
                __typed = { "hello", "exit" }
                answer(200, '{"content":[{"type":"text","text":"ok"}],"stop_reason":"end_turn","usage":{"input_tokens":10,"cache_read_input_tokens":120000,"output_tokens":3}}')
                """, "");
        assertEquals("> over 100K tokens a request: dearer. \"assist new\" starts over.", last(result));
    }


    /**
     * A screen for run_program: {@code screen(w, h)} is a terminal that keeps its lines (the hidden window too), {@code term.current} and
     * {@code term.redirect} switch between them, {@code parallel.waitForAny} runs its functions as coroutines until one ends, and
     * {@code shell.run} writes "hello" and the command on the current terminal and returns {@code __runOk}, or never ends if {@code __runForever}.
     */
    private static final String SCREEN = """
            function screen(w, h)
              local lines, x, y, w0, h0 = {}, 1, 1, w, h
              local function blank() return string.rep(" ", w) end
              for i = 1, h do lines[i] = blank() end
              local t = {}
              function t.getSize() return w, h end
              function t.getCursorPos() return x, y end
              function t.setCursorPos(nx, ny) x, y = nx, ny end
              function t.write(text)
                text = tostring(text)
                if y >= 1 and y <= h then lines[y] = (lines[y]:sub(1, x - 1) .. text .. lines[y]:sub(x + #text)):sub(1, w) end
                x = x + #text
              end
              function t.blit(text) t.write(text) end
              function t.clearLine() lines[y] = blank() end
              function t.clear() for i = 1, h do lines[i] = blank() end end
              function t.scroll(n) for _ = 1, n do table.remove(lines, 1) lines[h] = blank() end end
              function t.getLine(i) return lines[i] end
              function t.reposition(_, _, nw, nh)
                w, h = nw, nh
                for i = 1, h do lines[i] = ((lines[i] or "") .. blank()):sub(1, w) end
                for i = h + 1, #lines do lines[i] = nil end
              end
              function t.setTextScale(scale) t.reposition(1, 1, math.floor(w0 / scale), math.floor(h0 / scale)) end
              function t.isColour() return false end
              function t.setTextColour() end
              function t.setCursorBlink() end
              return t
            end
            __screen = screen(30, 5)
            __current = __screen
            term.current = function() return __current end
            term.redirect = function(target) local old = __current __current = target return old end
            window = { create = function(_, _, _, w, h) return screen(w, h) end }
            parallel = { waitForAny = function(...)
              local running = {}
              for i, f in ipairs({ ... }) do running[i] = coroutine.create(f) end
              while true do
                for _, co in ipairs(running) do
                  local ok, err = coroutine.resume(co)
                  if not ok then error(err, 0) end
                  if coroutine.status(co) == "dead" then return end
                end
              end
            end }
            os.pullEventRaw = function() return "timer", __ticks end
            __runOk = true
            shell = { run = function(command)
              __ran = command
              if __runForever then while true do coroutine.yield() end end
              if __program then __program() end
              local t = term.current()
              t.write("hello " .. command)
              local _, y = t.getCursorPos()
              t.setCursorPos(1, y + 1)
              return __runOk
            end }
            __screen.write("old chat")
            __screen.setCursorPos(1, 2)
            """;

    /**
     * A monitor on top for run_program: {@code __monitor} is a 12 x 3 screen with "old" on its first line and the cursor below it;
     * {@code peripheral.call} reaches it, gives 7 for the helm's {@code getSpeed} on back, and is kept as {@code __call}. The program run
     * is {@code __program}.
     */
    private static final String MONITOR = SCREEN + """
            __monitor = screen(12, 3)
            __monitor.write("old")
            __monitor.setCursorPos(1, 2)
            peripheral.hasType = function(name, kind) return name == "top" and kind == "monitor" end
            peripheral.call = function(name, method, ...)
              if name == "top" then return __monitor[method](...) end
              if name == "back" and method == "getSpeed" then return 7 end
              error("no peripheral " .. tostring(name), 0)
            end
            __call = peripheral.call
            """;

    private static String run(String input) {
        return "{\"id\":\"p\",\"name\":\"run_program\",\"input\":" + input + "}";
    }

    @Test
    void runProgramRunsOnTheScreenAfterAYesAndReadsBackWhatItPrinted() throws IOException {
        LuaRun.Result result = use(SCREEN, run("{\"command\":\"dock\"}"), true, """
                print(__screen.getLine(1), __screen.getLine(2), tostring(__current == __screen))
                """);
        assertNull(result.error());
        assertEquals(List.of("ASK Let the daemon run: dock (up to 10s)? (y/n) ", "p\tdock: ended\nhello dock\tnil",
                "old chat                      \thello dock                    \ttrue"), result.out(),
                "the player saw it on the screen, the model gets only what the program printed, and the screen is the terminal again");
    }

    @Test
    void runProgramRunsNothingOnANo() throws IOException {
        LuaRun.Result result = use(SCREEN, run("{\"command\":\"dock\"}"), false, "print(tostring(__ran))");
        assertEquals(List.of("ASK Let the daemon run: dock (up to 10s)? (y/n) ", "p\tthe player said no\ttrue", "nil"), result.out());
    }

    @Test
    void runProgramSaysHowItEnded() throws IOException {
        assertEquals("p\tdock: ended with an error\nhello dock\tnil", last(use(SCREEN + "__runOk = false\n", run("{\"command\":\"dock\"}"), true)));
        LuaRun.Result stopped = use(SCREEN + "__runForever = true\n", run("{\"command\":\"goto 1 2 3\",\"seconds\":3}"), true);
        assertEquals(List.of("ASK Let the daemon run: goto 1 2 3 (up to 3s)? (y/n) ", "p\tgoto 1 2 3: stopped after 3s\n\tnil"), stopped.out());
    }

    @Test
    void runProgramReadsBackWhatTheProgramDrewOnAMonitorAfterWhatItPrinted() throws IOException {
        LuaRun.Result result = use(MONITOR + """
                __program = function() peripheral.call("top", "write", "hi") peripheral.call("top", "setCursorPos", 3, 3) peripheral.call("top", "write", "ok") end
                """, run("{\"command\":\"dock\"}"), true, """
                print(__monitor.getLine(1), __monitor.getLine(2), tostring(peripheral.call == __call))
                """);
        assertNull(result.error());
        assertEquals(List.of("ASK Let the daemon run: dock (up to 10s)? (y/n) ", "p\tdock: ended\nhello dock\n\nmonitor top:\nhi\n  ok\tnil",
                "old         \thi          \ttrue"), result.out(),
                "the copy starts blank at the monitor's cursor, the monitor itself drew it all, and peripheral.call is put back");
    }

    @Test
    void runProgramListsOnlyMonitorsDrawnOnAndPassesOtherCallsThrough() throws IOException {
        LuaRun.Result result = use(MONITOR + """
                __program = function() __size = peripheral.call("top", "getSize") __speed = peripheral.call("back", "getSpeed") end
                """, run("{\"command\":\"dock\"}"), true, "print(__size, __speed)");
        assertEquals(List.of("ASK Let the daemon run: dock (up to 10s)? (y/n) ", "p\tdock: ended\nhello dock\tnil", "12\t7"), result.out());
        assertEquals("p\tdock: ended\nhello dock\n\nmonitor top:\n(blank)\tnil", last(use(MONITOR + """
                __program = function() peripheral.call("top", "clear") end
                """, run("{\"command\":\"dock\"}"), true)), "a monitor cleared and left blank is still named");
    }

    @Test
    void runProgramFollowsAMonitorsTextScale() throws IOException {
        assertEquals("p\tdock: ended\nhello dock\n\nmonitor top:\nlow\tnil", last(use(MONITOR + """
                __program = function()
                  peripheral.call("top", "setTextScale", 0.5)
                  peripheral.call("top", "setCursorPos", 1, 6)
                  peripheral.call("top", "write", "low")
                end
                """, run("{\"command\":\"dock\"}"), true)), "at half scale the 12 x 3 monitor is 24 x 6, so row 6 is kept");
    }

    @Test
    void runProgramPutsTheTerminalAndPeripheralCallBackWhenTheRunFails() throws IOException {
        LuaRun.Result result = use(MONITOR + """
                __program = function() peripheral.call("top", "write", "hi") error("boom", 0) end
                """, run("{\"command\":\"dock\"}"), true, "print(tostring(peripheral.call == __call), tostring(__current == __screen))");
        assertEquals(List.of("ASK Let the daemon run: dock (up to 10s)? (y/n) ", "p\tboom\ttrue", "true\ttrue"), result.out());
    }

    @Test
    void runProgramKeepsItsSecondsBetweenOneAndSixty() throws IOException {
        assertEquals("ASK Let the daemon run: dock (up to 60s)? (y/n) ", use(SCREEN, run("{\"command\":\"dock\",\"seconds\":500}"), false).out().get(0));
        assertEquals("ASK Let the daemon run: dock (up to 1s)? (y/n) ", use(SCREEN, run("{\"command\":\"dock\",\"seconds\":0}"), false).out().get(0));
        assertEquals("p\tno command\ttrue", last(use(SCREEN, run("{\"command\":\" \"}"), true)));
    }

}
