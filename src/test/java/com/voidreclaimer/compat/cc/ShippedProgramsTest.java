package com.voidreclaimer.compat.cc;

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

    private static void inTheRom(String name) throws IOException {
        assertTrue(Files.isRegularFile(ROOT.resolve(ROM + "programs/" + name + ".lua")), "CC builds its ROM from data/computercraft/lua/rom: no program " + name);
        assertTrue(read(ROM + "help/" + name + ".txt").startsWith(name + " "), "the help page, which CC's help program shows, names the program first: " + name);
    }

    @Test
    void theProgramsAndTheirHelpAreInTheRomPath() throws IOException {
        inTheRom("survey");
        inTheRom("vessels");
        inTheRom("mine");
        inTheRom("vr");
    }

    /** {@code vr} runs each of its commands from {@code /rom/programs/<name>.lua}, and its list sends the player to {@code help <name>}. */
    @Test
    void everyCommandVrNamesIsAProgramInTheRomWithItsOwnHelp() throws IOException {
        Set<String> commands = all(Pattern.compile("\\{ name = \"(\\w+)\""), read(ROM + "programs/vr.lua"));
        assertTrue(commands.containsAll(Set.of("survey", "vessels", "dock", "mine")), "vr's table of commands was not found, or lost one: " + commands);
        for (String command : commands) {
            inTheRom(command);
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
}
