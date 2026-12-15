package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The {@code survey}, {@code vessels} and {@code vr} programs we put in CC: Tweaked's ROM (CC track, item 13) are Lua, which no Java compiler reads: a
 * peripheral function renamed, a type id changed or a table key dropped would leave a program printing nothing, and only a player at a
 * computer would find out. This reads each program beside the sources it talks to, as {@link DockProgramTest} does for {@code dock}. What they print
 * when run is {@link LuaProgramsTest}'s, on CC's own Lua VM with stand-in peripherals.
 */
class ShippedProgramsTest {
    private static final Path ROOT = root();
    private static final String ROM = "src/main/resources/data/computercraft/lua/rom/";
    private static final String CC = "src/main/java/com/voidreclaimer/compat/cc/";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String read(String file) throws IOException {
        return Files.readString(ROOT.resolve(file));
    }

    private static Set<String> all(Pattern pattern, String text) {
        Set<String> found = new TreeSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            found.add(m.group(1));
        }
        return found;
    }

    /** The Lua functions a peripheral's source offers. */
    private static Set<String> offered(String source) throws IOException {
        return all(Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\("), read(source));
    }

    /** The keys a readings class puts in its tables. */
    private static Set<String> keys(String source) throws IOException {
        return all(Pattern.compile("table\\.put\\(\"(\\w+)\""), read(source));
    }

    /** The keys one method of a readings class puts in its table: {@code out.put("...")} between its declaration and its closing brace. */
    private static Set<String> keysOf(String source, String method) throws IOException {
        String text = read(source);
        int from = text.indexOf("static Map<String, Object> " + method + "(");
        assertTrue(from >= 0, source + " has no readings method " + method);
        int to = text.indexOf("\n    }\n", from);
        return all(Pattern.compile("out\\.put\\(\"(\\w+)\""), text.substring(from, to));
    }

    /** The keys a program reads from a table it holds in {@code variable}, with its {@code --} comment lines left out. */
    private static Set<String> readFrom(String program, String variable) {
        return all(Pattern.compile("\\b" + variable + "\\.(\\w+)"), program.replaceAll("(?m)^\\s*--.*$", ""));
    }

    private static void inTheRom(String name) throws IOException {
        assertTrue(Files.isRegularFile(ROOT.resolve(ROM + "programs/" + name + ".lua")), "CC builds its ROM from data/computercraft/lua/rom: no program " + name);
        assertTrue(read(ROM + "help/" + name + ".txt").startsWith(name + " "), "the help page, which CC's help program shows, names the program first: " + name);
    }

    @Test
    void theProgramsAndTheirHelpAreInTheRomPath() throws IOException {
        inTheRom("survey");
        inTheRom("vessels");
        inTheRom("mine");
        inTheRom("status");
        inTheRom("here");
        inTheRom("goto");
        inTheRom("intercept");
        inTheRom("vr");
    }

    /** {@code vr} runs each of its commands from {@code /rom/programs/<name>.lua}, and its list sends the player to {@code help <name>}. */
    @Test
    void everyCommandVrNamesIsAProgramInTheRomWithItsOwnHelp() throws IOException {
        Set<String> commands = all(Pattern.compile("\\{ name = \"(\\w+)\""), read(ROM + "programs/vr.lua"));
        assertTrue(commands.containsAll(Set.of("survey", "vessels", "dock", "mine", "status", "here", "goto", "intercept")), "vr's table of commands was not found, or lost one: " + commands);
        for (String command : commands) {
            inTheRom(command);
        }
    }

    /** The autorun file completes {@code vr}'s commands from a list of its own, and sets the completion of the three programs it names by their ROM path. */
    @Test
    void theCompletionOfVrListsTheCommandsVrRunsAndNamesProgramsInTheRom() throws IOException {
        Set<String> commands = all(Pattern.compile("\\{ name = \"(\\w+)\""), read(ROM + "programs/vr.lua"));
        String autorun = read(ROM + "autorun/void_reclaimer.lua");
        Matcher list = Pattern.compile("(?m)^local commands = \\{ (.*) \\}$").matcher(autorun);
        assertTrue(list.find(), "the autorun file's list of commands was not found");
        Set<String> completed = new TreeSet<>();
        for (String word : list.group(1).split(", ")) {
            completed.add(word.replace("\"", ""));
        }
        Set<String> expected = new TreeSet<>(commands);
        expected.add("help");
        assertEquals(expected, completed, "the completion lists the commands vr runs, and help, which vr also takes");
        Set<String> paths = all(Pattern.compile("setCompletionFunction\\(\"rom/programs/(\\w+)\\.lua\""), autorun);
        assertEquals(Set.of("vr", "mine", "assist"), paths, "the programs the autorun file completes");
        for (String path : paths) {
            assertTrue(Files.isRegularFile(ROOT.resolve(ROM + "programs/" + path + ".lua")), "CC finds a completion by the program's ROM path: no " + path);
        }
    }

    @Test
    void surveyFindsTheScannerAndTheTurtlesProspectorByTheirRealTypes() throws IOException {
        String program = read(ROM + "programs/survey.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:survey_scanner\")"), "it finds the Survey Scanner by type");
        assertTrue(read(CC + "SurveyScannerPeripheral.java").contains("super(level, pos, \"survey_scanner\")"), "the Survey Scanner's type is void_reclaimer:survey_scanner");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:ore_prospector\")"), "it finds a turtle's Ore Prospector by type");
        assertTrue(read(CC + "ProspectorTurtleUpgrade.java").contains("return \"void_reclaimer:ore_prospector\";"), "the turtle upgrade's peripheral type is void_reclaimer:ore_prospector");
    }

    @Test
    void surveyCallsOnlyWhatBothItsPeripheralsOffer() throws IOException {
        // any scanner.<name>, called straight or handed to pcall
        Set<String> called = all(Pattern.compile("\\bscanner\\.(\\w+)"), read(ROM + "programs/survey.lua"));
        Set<String> both = offered(CC + "SurveyScannerPeripheral.java");
        both.retainAll(offered(CC + "ProspectorTurtleUpgrade.java"));
        assertTrue(called.size() >= 2, "the pattern still finds the program's calls: " + called);
        Set<String> missing = new TreeSet<>(called);
        missing.removeAll(both);
        assertTrue(missing.isEmpty(), "survey.lua calls functions the scanner or the turtle's prospector lacks: " + missing + " (both offer " + both + ")");
    }

    @Test
    void surveyReadsOnlyTheKeysAMarkHas() throws IOException {
        Set<String> read = all(Pattern.compile("\\bmark\\.(\\w+)"), read(ROM + "programs/survey.lua"));
        Set<String> has = keys(CC + "ProspectorReadings.java");
        assertTrue(read.size() >= 5, "the pattern still finds the program's keys: " + read);
        Set<String> missing = new TreeSet<>(read);
        missing.removeAll(has);
        assertTrue(missing.isEmpty(), "survey.lua reads keys a mark does not have: " + missing + " (a mark has " + has + ")");
    }

    @Test
    void mineFindsTheTurtlesProspectorByItsRealTypeAndCallsOnlyWhatItOffers() throws IOException {
        String program = read(ROM + "programs/mine.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:ore_prospector\")"), "it finds the turtle's Ore Prospector by type");
        assertTrue(read(CC + "ProspectorTurtleUpgrade.java").contains("return \"void_reclaimer:ore_prospector\";"), "the turtle upgrade's peripheral type is void_reclaimer:ore_prospector");
        Set<String> called = all(Pattern.compile("\\bprospector\\.(\\w+)"), program);
        Set<String> offered = offered(CC + "ProspectorTurtleUpgrade.java");
        assertTrue(called.size() >= 2, "the pattern still finds the program's calls: " + called);
        Set<String> missing = new TreeSet<>(called);
        missing.removeAll(offered);
        assertTrue(missing.isEmpty(), "mine.lua calls functions the turtle's prospector lacks: " + missing + " (it offers " + offered + ")");
    }

    @Test
    void mineReadsOnlyTheKeysAMarkHas() throws IOException {
        Set<String> read = all(Pattern.compile("\\bmark\\.(\\w+)"), read(ROM + "programs/mine.lua"));
        Set<String> has = keys(CC + "ProspectorReadings.java");
        assertTrue(read.size() >= 4, "the pattern still finds the program's keys: " + read);
        Set<String> missing = new TreeSet<>(read);
        missing.removeAll(has);
        assertTrue(missing.isEmpty(), "mine.lua reads keys a mark does not have: " + missing + " (a mark has " + has + ")");
    }

    @Test
    void statusFindsTheCortexByItsRealTypeAndCallsOnlyWhatItOffers() throws IOException {
        String program = read(ROM + "programs/status.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:cortex\")"), "it finds the Cortex by type");
        assertTrue(read(CC + "CortexPocketUpgrade.java").contains("return \"void_reclaimer:cortex\";"), "the pocket upgrade's peripheral type is void_reclaimer:cortex");
        Set<String> called = all(Pattern.compile("\\bcortex\\.(\\w+)"), program);
        Set<String> offered = offered(CC + "CortexPocketUpgrade.java");
        assertTrue(called.size() >= 5, "the pattern still finds the program's calls: " + called);
        Set<String> missing = new TreeSet<>(called);
        missing.removeAll(offered);
        assertTrue(missing.isEmpty(), "status.lua calls functions the Cortex lacks: " + missing + " (it offers " + offered + ")");
    }

    /** Each table status reads, by the method of the readings class that makes it. */
    @Test
    void statusReadsOnlyTheKeysEachOfTheCortexsTablesHas() throws IOException {
        String program = read(ROM + "programs/status.lua");
        String readings = CC + "CortexReadings.java";
        checkKeys(program, "energy", 4, keysOf(readings, "energy"));
        checkKeys(program, "dust", 3, keysOf(readings, "dust"));
        checkKeys(program, "at", 3, keysOf(readings, "position"));
        checkKeys(program, "cloud", 3, keysOf(CC + "SkyReadings.java", "cloud"));
        checkKeys(program, "body", 9, keysOf(readings, "body"));
    }

    private static void checkKeys(String program, String variable, int atLeast, Set<String> has) {
        Set<String> read = readFrom(program, variable);
        assertTrue(read.size() >= atLeast, "the pattern still finds the keys status.lua reads of " + variable + ": " + read);
        Set<String> missing = new TreeSet<>(read);
        missing.removeAll(has);
        assertTrue(missing.isEmpty(), "status.lua reads keys " + variable + " does not have: " + missing + " (it has " + has + ")");
    }

    @Test
    void hereFindsTheHelmAndTheCortexByTheirRealTypesAndCallsOnlyWhatEachOffers() throws IOException {
        String program = read(ROM + "programs/here.lua");
        String code = program.replaceAll("(?m)^\\s*--.*$", "");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:helm\")"), "it finds the Helm by type");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:cortex\")"), "it finds the Cortex by type");
        assertTrue(read(CC + "CortexPocketUpgrade.java").contains("return \"void_reclaimer:cortex\";"), "the pocket upgrade's peripheral type is void_reclaimer:cortex");
        Set<String> helmCalled = all(Pattern.compile("\\bhelm\\.(\\w+)"), code);
        Set<String> helmOffers = offered(CC + "HelmPeripheral.java");
        assertTrue(helmCalled.size() >= 6, "the pattern still finds the program's calls to the Helm: " + helmCalled);
        Set<String> missing = new TreeSet<>(helmCalled);
        missing.removeAll(helmOffers);
        assertTrue(missing.isEmpty(), "here.lua calls functions the Helm lacks: " + missing);
        Set<String> cortexCalled = all(Pattern.compile("\\bcortex\\.(\\w+)"), code);
        Set<String> cortexOffers = offered(CC + "CortexPocketUpgrade.java");
        assertTrue(cortexCalled.size() >= 3, "the pattern still finds the program's calls to the Cortex: " + cortexCalled);
        missing = new TreeSet<>(cortexCalled);
        missing.removeAll(cortexOffers);
        assertTrue(missing.isEmpty(), "here.lua calls functions the Cortex lacks: " + missing);
    }

    /** The keys here reads of the Helm's tables are keys the Helm puts there: its attitude, its velocity and a black hole of its list. */
    @Test
    void hereReadsOnlyKeysTheHelmAndTheCortexPutInTheirTables() throws IOException {
        String code = read(ROM + "programs/here.lua").replaceAll("(?m)^\\s*--.*$", "");
        String helm = read(CC + "HelmPeripheral.java");
        for (String key : new String[] {"pitch", "heading"}) {
            assertTrue(readFrom(code, "attitude").contains(key) && helm.contains("\"" + key + "\""), "the Helm's attitude has " + key);
        }
        assertTrue(readFrom(code, "attitude").size() == 2, "the pattern finds the keys here reads of the attitude: " + readFrom(code, "attitude"));
        assertTrue(helm.contains("\"speed\"") && code.contains("getVelocity().speed"), "the Helm's velocity has speed");
        Set<String> hole = readFrom(code, "hole");
        assertTrue(hole.containsAll(Set.of("kind", "distance", "reach")), "the pattern finds the keys here reads of a black hole: " + hole);
        for (String key : hole) {
            assertTrue(helm.contains("\"" + key + "\""), "a black hole of the Helm's list has " + key);
        }
        checkKeys(read(ROM + "programs/here.lua"), "cloud", 3, keysOf(CC + "SkyReadings.java", "cloud"));
        checkKeys(read(ROM + "programs/here.lua"), "at", 3, keysOf(CC + "CortexReadings.java", "position"));
    }

    @Test
    void vesselsFindsTheSensorByItsRealTypeAndCallsOnlyWhatItOffers() throws IOException {
        String program = read(ROM + "programs/vessels.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:vessel_sensor\")"), "it finds the Vessel Sensor by type");
        assertTrue(read(CC + "VesselSensorPeripheral.java").contains("\"vessel_sensor\""), "the Vessel Sensor's type is void_reclaimer:vessel_sensor");
        Set<String> called = all(Pattern.compile("\\bsensor\\.(\\w+)"), program);
        Set<String> offered = offered(CC + "VesselSensorPeripheral.java");
        assertTrue(called.size() >= 2, "the pattern still finds the program's calls: " + called);
        Set<String> missing = new TreeSet<>(called);
        missing.removeAll(offered);
        assertTrue(missing.isEmpty(), "vessels.lua calls functions the Vessel Sensor lacks: " + missing + " (it offers " + offered + ")");
    }

    @Test
    void vesselsReadsOnlyTheKeysAContactHas() throws IOException {
        Set<String> read = all(Pattern.compile("\\bcontact\\.(\\w+)"), read(ROM + "programs/vessels.lua"));
        Set<String> has = keys(CC + "VesselReadings.java");
        assertTrue(read.size() >= 6, "the pattern still finds the program's keys: " + read);
        Set<String> missing = new TreeSet<>(read);
        missing.removeAll(has);
        assertTrue(missing.isEmpty(), "vessels.lua reads keys a contact does not have: " + missing + " (a contact has " + has + ")");
    }

    /**
     * {@code goto} and {@code intercept} (n1214w-idea-vr-goto-intercept) find the Helm and the Vessel Sensor by their real types, call only what
     * each offers, read only the keys a contact, a ray's hit and the Helm's tables have, and hear the autopilot's end by its real name.
     */
    @Test
    void gotoAndInterceptCallOnlyWhatTheHelmAndTheSensorOfferAndReadOnlyKeysTheyHave() throws IOException {
        Set<String> helmOffers = offered(CC + "HelmPeripheral.java");
        String helm = read(CC + "HelmPeripheral.java");
        assertTrue(read(CC + "CCEventBridge.java").contains("AUTOPILOT_DONE = \"vr_autopilot_done\""), "the bridge's event name");
        for (String name : new String[] {"goto", "intercept"}) {
            String code = read(ROM + "programs/" + name + ".lua").replaceAll("(?m)^\\s*--.*$", "");
            assertTrue(code.contains("peripheral.find(\"void_reclaimer:helm\")"), name + " finds the Helm by type");
            assertTrue(code.contains("event == \"vr_autopilot_done\""), name + " hears the autopilot's end by its name");
            Set<String> called = all(Pattern.compile("\\bhelm\\.(\\w+)\\("), code);
            assertTrue(called.size() >= 10, "the pattern still finds " + name + "'s calls to the Helm: " + called);
            Set<String> missing = new TreeSet<>(called);
            missing.removeAll(helmOffers);
            assertTrue(missing.isEmpty(), name + ".lua calls functions the Helm lacks: " + missing);
            for (String key : readFrom(code, "over")) {
                assertTrue(helm.contains("\"" + key + "\""), name + " reads " + key + " of getLastAutopilotEnd(), which the Helm does not put there");
            }
        }
        String intercept = read(ROM + "programs/intercept.lua").replaceAll("(?m)^\\s*--.*$", "");
        assertTrue(intercept.contains("peripheral.find(\"void_reclaimer:vessel_sensor\")"), "intercept finds the Vessel Sensor by type");
        Set<String> sensorCalled = all(Pattern.compile("\\bsensor\\.(\\w+)"), intercept);
        assertEquals(Set.of("scan", "range"), sensorCalled, "what intercept asks of the sensor");
        assertTrue(offered(CC + "VesselSensorPeripheral.java").containsAll(sensorCalled), "the Vessel Sensor offers scan and range");
        checkKeys(intercept, "contact", 5, keys(CC + "VesselReadings.java"));
        String sensor = read(CC + "VesselSensorPeripheral.java");
        for (String key : readFrom(intercept, "hit")) {
            assertTrue(sensor.contains("out.put(\"" + key + "\""), "intercept reads " + key + " of a ray's hit, which range() does not put there");
        }
        Set<String> autopilot = readFrom(intercept, "now");
        assertTrue(autopilot.containsAll(Set.of("reached", "vessel")), "the pattern finds intercept's keys of getAutopilot(): " + autopilot);
        for (String key : autopilot) {
            assertTrue(helm.contains("out.put(\"" + key + "\""), "intercept reads " + key + " of getAutopilot(), which the Helm does not put there");
        }
    }

    /** assist's own usage lines, one a command, each on one line of a computer's 51 columns (a pocket's 26 wrap anyway). */
    @Test
    void assistsUsageLinesFitAComputersScreen() throws IOException {
        Set<String> lines = all(Pattern.compile("print\\(\"(assist [^\"]*)\"\\)"), read(ROM + "programs/assist.lua"));
        assertTrue(lines.size() >= 6, "the pattern still finds the usage lines: " + lines);
        for (String line : lines) {
            assertTrue(line.length() <= 51, "\"" + line + "\" is " + line.length() + " characters: a computer's screen is 51 wide, so it wraps");
        }
    }

    /** vr's list prints each command as "  %-16s %s": 19 columns before what it does, so that is 32 at most on a computer's 51. */
    @Test
    void vrsListFitsAComputersScreen() throws IOException {
        Set<String> whats = all(Pattern.compile("what = \"([^\"]*)\""), read(ROM + "programs/vr.lua"));
        assertTrue(whats.size() >= 9, "the pattern still finds the commands: " + whats);
        for (String what : whats) {
            assertTrue(19 + what.length() <= 51, "vr's line for \"" + what + "\" is " + (19 + what.length()) + " characters: a computer's screen is 51 wide, so it wraps");
        }
    }
}
