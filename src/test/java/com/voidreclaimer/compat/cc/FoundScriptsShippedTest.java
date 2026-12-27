package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.relic.FoundScripts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The old scripts we put in the archive (CC track, item 11) are Lua, which no Java compiler reads, and the owner's rule is that they keep working
 * ("finding old scripts that function well"). A peripheral function renamed, a type id changed or an event renamed would leave a found program doing
 * nothing, and only a player at a computer would find out. This reads each program beside the sources it talks to, as {@link ShippedProgramsTest}
 * does for the programs in CC's ROM. What they print when run, on CC's own Lua VM, is {@link LuaProgramsTest}'s.
 */
class FoundScriptsShippedTest {
    private static final Path ROOT = root();
    private static final String SCRIPTS = "src/main/resources/data/void_reclaimer/found_scripts/";
    private static final String CC = "src/main/java/com/voidreclaimer/compat/cc/";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String read(String file) throws IOException {
        return LuaFunctionSources.read(ROOT, file);
    }

    private static Set<String> all(Pattern pattern, String text) {
        Set<String> found = new TreeSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            found.add(m.group(1));
        }
        return found;
    }

    private static Set<String> offered(String source) throws IOException {
        return all(Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\("), read(source));
    }

    private static void assertSubset(Set<String> used, Set<String> offered, String what) {
        Set<String> missing = new TreeSet<>(used);
        missing.removeAll(offered);
        assertTrue(missing.isEmpty(), what + ": " + missing + " (offered: " + offered + ")");
    }

    @Test
    void everyFileInTheFolderIsPlacedAsAScript() throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(ROOT.resolve(SCRIPTS))) {
            files = walk.filter(Files::isRegularFile).toList();
        }
        assertTrue(!files.isEmpty(), "there is at least one found script");
        for (Path file : files) {
            String path = "found_scripts/" + ROOT.resolve(SCRIPTS).relativize(file).toString().replace('\\', '/');
            assertTrue(FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", path)).isPresent(), path + " is not placed as a script and would never show");
        }
    }

    @Test
    void shelterIsOnTheShipKindFromTheRainOn() {
        FoundScripts.Script shelter = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/4/shelter.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), shelter.kind());
        assertEquals(4, shelter.order(), "log 4 of the ship kind is The Rain, which the program's comment names");
    }

    @Test
    void advisoryIsOnTheMindKindFromItsFirstLogTheAdvisory() {
        FoundScripts.Script advisory = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/mind/1/advisory.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "mind"), advisory.kind());
        assertEquals(1, advisory.order(), "log 1 of the mind kind is Advisory, which the program's comment names");
    }

    @Test
    void squareIsOnTheShipKindFromItsFifthLogTheLots() {
        FoundScripts.Script square = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/5/square.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), square.kind());
        assertEquals(5, square.order(), "log 5 of the ship kind is The Lots, which the program's comment names");
    }

    @Test
    void squareFindsItsPeripheralsByTheirRealTypesAndCallsOnlyWhatTheyOffer() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/5/square.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:holo_projector\")") && read(CC + "HoloPeripheral.java").contains("VoidReclaimer.id(\"holo_projector\").toString()"), "the Holo Projector's type");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:charging_pad\")") && read(CC + "ChargingPadPeripheral.java").contains("VoidReclaimer.id(\"charging_pad\").toString()"), "the Charging Pad's type");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:sky_sensor\")") && read(CC + "SkySensorPeripheral.java").contains("super(level, pos, \"sky_sensor\")"), "the Sky Sensor's type");
        assertTrue(program.contains("peripheral.find(\"energy_storage\")"), "any energy store, by CC's own type");

        Set<String> board = all(Pattern.compile("\\bboard\\.(\\w+)\\("), program);
        assertTrue(board.contains("setLines"), "the pattern still finds the program's board calls: " + board);
        assertSubset(board, offered(CC + "HoloPeripheral.java"), "square.lua calls what a Holo Projector lacks");
        Set<String> pad = all(Pattern.compile("\\bpad\\.(\\w+)\\("), program);
        assertTrue(pad.contains("getDrones"), "the pattern still finds the program's pad calls: " + pad);
        assertSubset(pad, offered(CC + "ChargingPadPeripheral.java"), "square.lua calls what a Charging Pad lacks");
        Set<String> sky = all(Pattern.compile("\\bsky\\.(\\w+)\\("), program);
        assertTrue(sky.contains("getWeather"), "the pattern still finds the program's sky calls: " + sky);
        assertSubset(sky, offered(CC + "SkySensorPeripheral.java"), "square.lua calls what a Sky Sensor lacks");
    }

    @Test
    void squareReadsOnlyKeysTheDroneAndTheWeatherTablesHave() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/5/square.lua");
        Set<String> drone = all(Pattern.compile("\\bdrone\\.(\\w+)"), program);
        assertTrue(drone.containsAll(Set.of("id", "status")), "the pattern still finds the program's drone keys: " + drone);
        assertSubset(drone, all(Pattern.compile("table\\.put\\(\"(\\w+)\""), read(CC + "ChargingPadPeripheral.java")), "square.lua reads keys a drone's table lacks");
        Set<String> weather = all(Pattern.compile("\\bnow\\.(\\w+)"), program);
        assertTrue(weather.containsAll(Set.of("state", "id", "secondsLeft")), "the pattern still finds the program's weather keys: " + weather);
        assertSubset(weather, all(Pattern.compile("out\\.put\\(\"(\\w+)\""), read(CC + "SkyReadings.java")), "square.lua reads keys a weather reading lacks");
        assertTrue(read(CC + "SkyReadings.java").contains("\"calm\""), "the program's 'calm' state is the one the sensor reports");
        assertTrue(program.contains("\"working\"") && read("src/main/java/com/voidreclaimer/helper/HelperStatus.java").toLowerCase(java.util.Locale.ROOT).contains("working"), "the status the program counts is one a drone reports");
    }

    @Test
    void shelterFindsTheSensorAndTheDoorsByTheirRealTypes() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/4/shelter.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:sky_sensor\")"), "it finds the Sky Sensor by type");
        assertTrue(read(CC + "SkySensorPeripheral.java").contains("super(level, pos, \"sky_sensor\")"), "the Sky Sensor's type is void_reclaimer:sky_sensor");
        assertTrue(program.contains("[\"void_reclaimer:hull_door\"]") && read(CC + "DoorPeripheral.java").contains("super(level, pos, \"hull_door\")"), "the Hull Door's type");
        assertTrue(program.contains("[\"void_reclaimer:sliding_hatch\"]") && read(CC + "SlidingHatchPeripheral.java").contains("super(level, pos, \"sliding_hatch\", "), "the Sliding Hatch's type");
        assertTrue(program.contains("[\"void_reclaimer:iris_hatch\"]") && read(CC + "IrisHatchPeripheral.java").contains("super(level, pos, \"iris_hatch\", "), "the Iris Hatch's type");
    }

    @Test
    void shelterCallsOnlyWhatTheSensorAndEveryDoorOffer() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/4/shelter.lua");
        Set<String> sky = all(Pattern.compile("\\bsky\\.(\\w+)"), program);
        assertTrue(sky.size() >= 3, "the pattern still finds the program's sensor calls: " + sky);
        assertSubset(sky, offered(CC + "SkySensorPeripheral.java"), "shelter.lua calls what the Sky Sensor lacks");

        Set<String> door = all(Pattern.compile("\\bdoor\\.(\\w+)"), program);
        assertTrue(door.size() >= 3, "the pattern still finds the program's door calls: " + door);
        Set<String> every = offered(CC + "DoorPeripheral.java");
        every.retainAll(offered(CC + "MovingDoorPeripheral.java"));
        assertSubset(door, every, "shelter.lua calls what a kind of door lacks");
    }

    @Test
    void shelterReadsTheWeatherTheSensorTellsAndTheEventsItSends() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/4/shelter.lua");
        Set<String> keys = all(Pattern.compile("\\bnow\\.(\\w+)"), program);
        assertTrue(keys.contains("state") && keys.contains("id"), "the pattern still finds the program's keys: " + keys);
        assertSubset(keys, all(Pattern.compile("out\\.put\\(\"(\\w+)\""), read(CC + "SkyReadings.java")), "shelter.lua reads keys a weather reading lacks");

        String events = read(CC + "CCEventBridge.java");
        for (String event : all(Pattern.compile("\"(vr_weather_\\w+)\""), program)) {
            assertTrue(events.contains("\"" + event + "\""), "the bridge sends no event " + event);
        }
        assertTrue(program.contains("\"vr_weather_warning\"") && program.contains("\"vr_weather_ended\""), "it shelters on the warning and opens on the end");
        assertTrue(read(CC + "SkyReadings.java").contains("\"calm\""), "the program's 'calm' state is the one the sensor reports");
    }
    @Test
    void lastBurnIsOnTheShipKindFromItsSixthLogTheLastBurn() {
        FoundScripts.Script lastBurn = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/6/last-burn.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), lastBurn.kind());
        assertEquals(6, lastBurn.order(), "log 6 of the ship kind is Last Burn, which the program's comment names");
    }

    @Test
    void lastBurnCallsOnlyTheTurtleFunctionsCcDocuments() throws IOException {
        // CC's own turtle API is in a jar the unit tests do not load, so these are its documented functions, by name
        Set<String> turtle = Set.of("getFuelLevel", "getItemCount", "detect", "dig", "forward", "back", "turnLeft", "turnRight", "up", "down", "inspect", "suck", "drop", "select");
        String program = read(SCRIPTS + "void_reclaimer/ship/6/last-burn.lua");
        Set<String> called = all(Pattern.compile("\\bturtle\\.(\\w+)"), program);
        assertTrue(called.containsAll(Set.of("getFuelLevel", "getItemCount", "detect", "dig", "forward", "back")), "the pattern still finds the program's turtle calls: " + called);
        assertSubset(called, turtle, "last-burn.lua calls what a turtle lacks");
        assertTrue(program.contains("\"unlimited\""), "a turtle with fuel switched off reports 'unlimited', which the program handles");
    }

    @Test
    void theCountIsOnTheShipKindFromItsFirstLogTheCount() {
        FoundScripts.Script count = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/1/the-count.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), count.kind());
        assertEquals(1, count.order(), "log 1 of the ship kind is The Count, which the program's comment names");
    }

    @Test
    void theCountCallsOnlyTheTurtleFunctionsCcDocuments() throws IOException {
        // CC's own turtle API is in a jar the unit tests do not load, so these are its documented functions, by name
        Set<String> turtle = Set.of("getItemCount", "getItemDetail", "select", "suck", "drop", "dropDown", "dropUp");
        String program = read(SCRIPTS + "void_reclaimer/ship/1/the-count.lua");
        Set<String> called = all(Pattern.compile("\\bturtle\\.(\\w+)"), program);
        assertTrue(called.containsAll(Set.of("getItemCount", "getItemDetail", "select", "suck", "dropDown")), "the pattern still finds the program's turtle calls: " + called);
        assertSubset(called, turtle, "the-count.lua calls what a turtle lacks");
    }

    @Test
    void theCountFindsTheSiphonByItsRealTypeAndCallsOnlyWhatASiphonOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/1/the-count.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:cloud_siphon\")"), "it finds the siphon by type");
        assertTrue(read("src/main/java/com/voidreclaimer/registry/ModBlockEntities.java").contains("BLOCK_ENTITIES.register(\"cloud_siphon\""), "the siphon's block entity, which names its peripheral's type, is void_reclaimer:cloud_siphon");
        Set<String> called = all(Pattern.compile("\\bsiphon\\.(\\w+)\\("), program);
        assertTrue(called.containsAll(Set.of("getItems", "getDensity", "getSpeed")), "the pattern still finds the program's siphon calls: " + called);
        Set<String> siphon = all(Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\(CloudSiphonBlockEntity "), read(CC + "MachinePeripheral.java"));
        assertSubset(called, siphon, "the-count.lua calls what a Cloud Siphon lacks");
    }

    @Test
    void ledgerIsOnTheShipKindFromItsThirdLogTheForestTrade() {
        FoundScripts.Script ledger = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/3/ledger.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), ledger.kind());
        assertEquals(3, ledger.order(), "log 3 of the ship kind is The Forest Trade, which the program's comment names");
    }

    @Test
    void ledgerFindsInventoriesByCcsOwnTypeAndCallsOnlyWhatAnInventoryOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/3/ledger.lua");
        assertTrue(program.contains("peripheral.find(\"inventory\")"), "it finds every chest and other inventory by CC's own generic type");
        // CC's own inventory peripheral is in a jar the unit tests do not load, so these are its documented methods and stack keys, by name
        Set<String> called = all(Pattern.compile("\\bstore\\.(\\w+)"), program);
        assertTrue(called.contains("list"), "the pattern still finds the program's inventory calls: " + called);
        assertSubset(called, Set.of("size", "list", "getItemDetail", "getItemLimit", "pushItems", "pullItems"), "ledger.lua calls what an inventory lacks");
        assertEquals(Set.of("name", "count"), all(Pattern.compile("\\bstack\\.(\\w+)"), program), "a stack in list() has a name and a count");
        assertTrue(program.contains("peripheral.getName(store)"), "it names a store as CC does, so a store that came or went is told from the names");
    }

    @Test
    void stowageIsOnTheShipKindBesideManifestFromTheManifestLog() {
        FoundScripts.Script stowage = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/7/stowage.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), stowage.kind());
        assertEquals(7, stowage.order(), "log 7 of the ship kind is Manifest, which the program's comment names");
    }

    @Test
    void stowageFindsInventoriesByCcsOwnTypeAndCallsOnlyWhatAnInventoryOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/stowage.lua");
        assertTrue(program.contains("peripheral.find(\"inventory\")"), "it finds every chest and other inventory by CC's own generic type");
        // CC's own inventory peripheral is in a jar the unit tests do not load, so these are its documented methods and stack keys, by name
        Set<String> called = all(Pattern.compile("\\bstore\\.(\\w+)"), program);
        assertEquals(Set.of("size", "list"), called, "the program asks an inventory for its size and what it holds, and nothing else");
        assertSubset(called, Set.of("size", "list", "getItemDetail", "getItemLimit", "pushItems", "pullItems"), "stowage.lua calls what an inventory lacks");
        assertEquals(Set.of("name", "count"), all(Pattern.compile("\\bstack\\.(\\w+)"), program), "a stack in list() has a name and a count");
        assertTrue(program.contains("peripheral.getName(store)"), "it names a store as CC does");
    }

    @Test
    void worthIsOnTheShipKindBesideLedgerFromTheForestTradeLog() {
        FoundScripts.Script worth = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/3/worth.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), worth.kind());
        assertEquals(3, worth.order(), "log 3 of the ship kind is The Forest Trade, which the program's comment names");
    }

    @Test
    void worthFindsInventoriesByCcsOwnTypeAndCallsOnlyWhatAnInventoryOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/3/worth.lua");
        assertTrue(program.contains("peripheral.find(\"inventory\")"), "it finds every chest and other inventory by CC's own generic type");
        // CC's own inventory peripheral is in a jar the unit tests do not load, so these are its documented methods and stack keys, by name
        Set<String> called = all(Pattern.compile("\\bstore\\.(\\w+)"), program);
        assertEquals(Set.of("list"), called, "the program asks an inventory for what it holds, and nothing else");
        assertSubset(called, Set.of("size", "list", "getItemDetail", "getItemLimit", "pushItems", "pullItems"), "worth.lua calls what an inventory lacks");
        assertEquals(Set.of("name", "count"), all(Pattern.compile("\\bstack\\.(\\w+)"), program), "a stack in list() has a name and a count");
    }

    @Test
    void deskIsOnTheShipKindBesideManifestFromTheManifestLog() {
        FoundScripts.Script desk = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/7/desk.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), desk.kind());
        assertEquals(7, desk.order(), "log 7 of the ship kind is Manifest, which the program's comment names");
    }

    @Test
    void deskCallsOnlyCcsDiskAndFileCallsAndIsBrokenByAnEventNameCcNeverSends() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/desk.lua");
        // CC's disk and fs APIs are in a jar the unit tests do not load, so these are its documented calls, by name
        assertEquals(Set.of("getMountPath", "hasData", "getLabel"), all(Pattern.compile("\\bdisk\\.(\\w+)"), program), "the program asks a drive what its disk is, and sets nothing");
        assertEquals(Set.of("list", "isDir", "combine"), all(Pattern.compile("\\bfs\\.(\\w+)"), program), "the program only reads the disk's top level");
        // the events CC's disk drive sends: "disk" when a disk goes in (with the drive's name) and "disk_eject" when it comes out
        Set<String> waited = all(Pattern.compile("\\bevent == \"(\\w+)\""), program);
        assertEquals(Set.of("disk_insert", "disk_eject"), waited, "the program tells a disk going in from one coming out by the event's name");
        assertTrue(waited.contains("disk_eject"), "the name CC sends for a disk coming out is the one the file has right");
        assertFalse(waited.contains("disk"), "the file as found is broken on purpose by never asking for the name CC sends for a disk going in, which is plain disk");
        assertTrue(program.contains("while true do print(os.pullEvent()) end"), "its comment gives a player the line that shows the machine's own name for it");
    }

    @Test
    void stokeIsOnTheShipKindBesideFurnacesFromTheFurnacesLog() {
        FoundScripts.Script stoke = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/2/stoke.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), stoke.kind());
        assertEquals(2, stoke.order(), "log 2 of the ship kind is The Furnaces, which the program's comment names");
    }

    @Test
    void stokeCallsOnlyCcsRedstoneApiAndIsBrokenByHavingNoWaitAtAll() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/2/stoke.lua");
        // CC's redstone API is in a jar the unit tests do not load, so these are its documented calls, by name
        assertEquals(Set.of("getSides", "getInput"), all(Pattern.compile("\\bredstone\\.(\\w+)"), program), "the program reads the sides and what is on them, and sets nothing");
        // the break: a program that waits for nothing, as the file's comment says every other one does
        for (String wait : List.of("os.pullEvent", "os.pullEventRaw", "os.sleep", "sleep(", "os.startTimer", "coroutine.yield", "parallel.", "read(")) {
            assertFalse(program.contains(wait), "the file as found is broken on purpose by never waiting, but it has " + wait);
        }
        assertTrue(program.contains("Too long without yielding"), "its comment names the message CC gives, so a player can find the line to read");
    }

    @Test
    void formationIsOnTheShipKindBesideLastBurnInItsSixthLog() {
        FoundScripts.Script formation = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/6/formation.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), formation.kind());
        assertEquals(6, formation.order(), "log 6 of the ship kind is Last Burn, which the program's comment names");
    }

    @Test
    void formationCallsOnlyWhatTheHelmPeripheralOffersAndTheAutopilotNamesItReads() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/6/formation.lua");
        Set<String> called = all(Pattern.compile("\\bhelm\\.(\\w+)"), program);
        assertTrue(called.containsAll(Set.of("getPilot", "isDocked", "getAutopilot", "matchVelocity", "clearAutopilot", "clearInput")), "the pattern still finds the program's Helm calls: " + called);
        assertSubset(called, offered(CC + "HelmPeripheral.java"), "formation.lua calls what the Helm peripheral lacks");
        assertTrue(read(CC + "HelmPeripheral.java").contains("out.put(\"vessel\""), "getAutopilot names the vessel a match keeps pace with, which the program reads");
        assertTrue(read("src/main/java/com/voidreclaimer/ship/Autopilot.java").contains("record MatchVelocity("), "the command's name the program checks for exists");
    }

    @Test
    void fuelGaugeIsOnTheShipKindBesideLastBurnAndReadsTheKeysTheHelmGives() throws IOException {
        FoundScripts.Script gauge = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/6/fuel-gauge.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), gauge.kind());
        assertEquals(6, gauge.order(), "log 6 of the ship kind is Last Burn, which the program's comment names");
        String program = read(SCRIPTS + "void_reclaimer/ship/6/fuel-gauge.lua");
        assertSubset(all(Pattern.compile("\\bhelm\\.(\\w+)"), program), offered(CC + "HelmPeripheral.java"), "fuel-gauge.lua calls what the Helm peripheral lacks");
        String helm = read(CC + "HelmPeripheral.java");
        for (String key : List.of("fuel", "fuelCapacity", "energy", "energyCapacity")) {
            assertTrue(helm.contains("out.put(\"" + key + "\""), "getSupplies gives " + key + ", which the program reads once mended");
            assertTrue(program.contains("supplies." + key), "the program reads " + key);
        }
    }

    @Test
    void brakingIsOnTheShipKindBesideLastBurnAndReadsTheSpeedAndThePushTheHelmGives() throws IOException {
        FoundScripts.Script script = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/6/braking.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), script.kind());
        assertEquals(6, script.order(), "log 6 of the ship kind is Last Burn, which the program's comment names");
        String program = read(SCRIPTS + "void_reclaimer/ship/6/braking.lua");
        Set<String> called = all(Pattern.compile("\\bhelm\\.(\\w+)"), program);
        assertEquals(Set.of("isOnShip", "getVelocity", "getAcceleration", "getG"), called, "the program's Helm calls");
        assertSubset(called, offered(CC + "HelmPeripheral.java"), "braking.lua calls what the Helm peripheral lacks");
        String helm = read(CC + "HelmPeripheral.java");
        assertTrue(helm.contains("out.put(\"speed\""), "getVelocity gives speed, which the program reads");
        assertTrue(helm.contains("in blocks per second squared"), "getAcceleration is in blocks per second squared, so the speed's unit is the push's unit once the slip is mended");
        assertTrue(helm.contains("blocks per second: {@code surge}"), "getVelocity is in blocks per second");
    }

    @Test
    void weatherNoteIsOnTheShipKindBesideShelterAndReadsTheKeysTheSkySensorGives() throws IOException {
        FoundScripts.Script note = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/4/weather-note.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), note.kind());
        assertEquals(4, note.order(), "log 4 of the ship kind is The Rain, which the program's comment names");
        String program = read(SCRIPTS + "void_reclaimer/ship/4/weather-note.lua");
        assertSubset(all(Pattern.compile("\\bsky\\.(\\w+)"), program), offered(CC + "SkySensorPeripheral.java"), "weather-note.lua calls what the Sky Sensor lacks");
        assertTrue(read(CC + "SkySensorPeripheral.java").contains("super(level, pos, \"sky_sensor\")"), "the Sky Sensor's real type is void_reclaimer:sky_sensor, which the file as found gets wrong on purpose");
        String readings = read(CC + "SkyReadings.java");
        for (String key : List.of("state", "id", "strength", "secondsLeft")) {
            assertTrue(readings.contains("out.put(\"" + key + "\""), "getWeather gives " + key + ", which the program reads once mended");
            assertTrue(program.contains("weather." + key), "the program reads " + key);
        }
    }

    @Test
    void rollCallIsOnTheMindKindFromItsSecondLogTheHandover() {
        FoundScripts.Script rollCall = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/mind/2/roll-call.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "mind"), rollCall.kind());
        assertEquals(2, rollCall.order(), "log 2 of the mind kind is Handover, which the program's comment names");
    }

    @Test
    void rollCallFindsTheRelaysByTheirRealTypeAndCallsOnlyWhatARelayOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/mind/2/roll-call.lua");
        assertTrue(program.contains("peripheral.hasType(name, \"void_reclaimer:relay\")"), "it finds a Relay by type, one of its types since it is a modem first");
        assertTrue(read(CC + "RelayPeripheral.java").contains("VoidReclaimer.id(\"relay\").toString()"), "the Relay's type is void_reclaimer:relay");
        assertTrue(read(CC + "RelayPeripheral.java").contains("PeripheralType.ofType(\"modem\", id())"), "and it is a modem first, with that type added");
        Set<String> called = all(Pattern.compile("\\brelay\\.(\\w+)\\("), program);
        called.addAll(all(Pattern.compile("peripheral\\.wrap\\(name\\)\\.(\\w+)\\("), program));
        assertTrue(called.size() >= 6, "the patterns still find the program's relay calls: " + called);
        assertSubset(called, offered(CC + "RelayPeripheral.java"), "roll-call.lua calls what a Relay lacks");
    }

    @Test
    void rollCallFindsTheSeatsByTheirRealTypeAndCallsOnlyWhatASeatOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/mind/2/roll-call.lua");
        assertTrue(program.contains("peripheral.hasType(name, \"void_reclaimer:uplink_seat\")"), "it finds an Uplink Seat by type");
        assertTrue(read(CC + "UplinkSeatPeripheral.java").contains("VoidReclaimer.id(\"uplink_seat\").toString()"), "the seat's type is void_reclaimer:uplink_seat");
        Set<String> called = all(Pattern.compile("\\bseat\\.(\\w+)\\("), program);
        assertTrue(called.size() >= 5, "the pattern still finds the program's seat calls: " + called);
        assertSubset(called, offered(CC + "UplinkSeatPeripheral.java"), "roll-call.lua calls what an Uplink Seat lacks");
    }

    @Test
    void rollCallListensForTheEventsTheRelayBridgeSends() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/mind/2/roll-call.lua");
        String events = read(CC + "CCEventBridge.java");
        for (String event : all(Pattern.compile("\"(vr_relay_\\w+)\""), program)) {
            assertTrue(events.contains("\"" + event + "\""), "the bridge sends no event " + event);
        }
        assertTrue(program.contains("\"vr_relay_offline\"") && program.contains("\"vr_relay_online\""), "it follows a relay going dark and coming back");
    }

    @Test
    void manifestIsOnTheShipKindFromItsLastLogTheManifest() {
        FoundScripts.Script manifest = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/7/manifest.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), manifest.kind());
        assertEquals(7, manifest.order(), "log 7 of the ship kind is Manifest, which the program's comment names");
    }

    @Test
    void manifestFindsTheChargingPadByItsRealTypeAndCallsOnlyWhatItOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/manifest.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:charging_pad\")"), "it finds the Charging Pad by type");
        assertTrue(read(CC + "ChargingPadPeripheral.java").contains("VoidReclaimer.id(\"charging_pad\").toString()"), "the pad's type is void_reclaimer:charging_pad");
        Set<String> called = all(Pattern.compile("\\bpad\\.(\\w+)\\("), program);
        assertTrue(called.contains("getDrones"), "the pattern still finds the program's pad calls: " + called);
        assertSubset(called, offered(CC + "ChargingPadPeripheral.java"), "manifest.lua calls what a Charging Pad lacks");
    }

    @Test
    void manifestReadsOnlyKeysAndJobsTheDroneTableHas() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/manifest.lua");
        Set<String> keys = all(Pattern.compile("\\b(?:drone|was)\\.(\\w+)"), program);
        assertTrue(keys.containsAll(Set.of("id", "battery", "status", "job", "carrying")), "the pattern still finds the program's drone keys: " + keys);
        assertSubset(keys, all(Pattern.compile("table\\.put\\(\"(\\w+)\""), read(CC + "ChargingPadPeripheral.java")), "manifest.lua reads keys a drone's table lacks");
        assertTrue(program.contains("== \"none\"") && read("src/main/java/com/voidreclaimer/helper/DroneJobs.java").contains("\"none\""), "the program's 'none' is the job a drone without one reports");
    }

    @Test
    void rotaIsOnTheShipKindBesideManifestFromTheManifestLog() {
        FoundScripts.Script rota = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/7/rota.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), rota.kind());
        assertEquals(7, rota.order(), "log 7 of the ship kind is Manifest, which the program's comment names");
    }

    @Test
    void rotaFindsTheChargingPadByItsRealTypeAndCallsOnlyWhatItOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/rota.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:charging_pad\")"), "it finds the Charging Pad by type");
        assertTrue(read(CC + "ChargingPadPeripheral.java").contains("VoidReclaimer.id(\"charging_pad\").toString()"), "the pad's type is void_reclaimer:charging_pad");
        Set<String> called = all(Pattern.compile("\\bpad\\.(\\w+)"), program);
        assertTrue(called.containsAll(Set.of("getDrones", "setFerry", "setMine", "setCollect")), "the pattern still finds the program's pad calls: " + called);
        assertSubset(called, offered(CC + "ChargingPadPeripheral.java"), "rota.lua calls what a Charging Pad lacks");
        assertTrue(!called.contains("clearJob"), "rota never takes a job away: that strands what the drone carries");
    }

    @Test
    void rotaReadsOnlyKeysAndJobsTheDroneTableHasAndGivesTheJobsTheArgumentsThePadWants() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/rota.lua");
        String pad = read(CC + "ChargingPadPeripheral.java");
        Set<String> keys = all(Pattern.compile("\\b(?:drone|seen)\\.(\\w+)"), program);
        assertTrue(keys.containsAll(Set.of("id", "battery", "job", "carrying", "yours", "source", "destination", "mine", "collect")), "the pattern still finds the program's drone keys: " + keys);
        Set<String> given = all(Pattern.compile("table\\.put\\(\"(\\w+)\""), pad);
        given.addAll(all(Pattern.compile("\\bput\\(table, \"(\\w+)\""), pad));
        assertSubset(keys, given, "rota.lua reads keys a drone's table lacks");
        Set<String> links = all(Pattern.compile("\\blink\\.(\\w+)"), program);
        assertEquals(Set.of("x", "y", "z"), links, "it reads a link's three coordinates");
        assertTrue(pad.contains("Map.of(\"x\", at.getX(), \"y\", at.getY(), \"z\", at.getZ())"), "a link is a table of x, y and z");
        for (String key : Set.of("source", "destination", "mine", "collect")) {
            assertTrue(pad.contains("put(table, \"" + key + "\""), "a drone's table has the link " + key);
        }
        String jobs = read("src/main/java/com/voidreclaimer/helper/DroneJobs.java");
        for (String job : Set.of("ferry", "mine", "collect", "none")) {
            assertTrue(jobs.contains("\"" + job + "\""), "the job a drone reports as " + job);
        }
        for (String call : List.of("setFerry(pad, ", "setMine(pad, ", "setCollect(pad, ")) {
            assertTrue(program.contains(call.replace("(pad, ", "")), "rota gives the job through " + call);
        }
        assertTrue(pad.contains("String id, int sourceX, int sourceY, int sourceZ, int destinationX, int destinationY, int destinationZ"), "setFerry takes the id and two places of three whole numbers");
        assertTrue(pad.contains("String id, int mineX, int mineY, int mineZ, int destinationX, int destinationY, int destinationZ"), "setMine takes the id and two places");
        assertTrue(pad.contains("String id, int x, int y, int z, Optional<Integer> tankX, Optional<Integer> tankY,"), "setCollect takes the id, one place and an optional Dust Tank");
    }

    @Test
    void dispatchIsOnTheShipKindBesideManifestFromTheManifestLog() {
        FoundScripts.Script dispatch = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/7/dispatch.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), dispatch.kind());
        assertEquals(7, dispatch.order(), "log 7 of the ship kind is Manifest, which the program's comment names");
    }

    @Test
    void dispatchFindsTheRailgunByItsRealTypeAndCallsOnlyWhatItOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/dispatch.lua");
        // A real computer lists a railgun by its block entity's type, not by the id of its generic methods (void_reclaimer:railgun): dispatch-gt.
        assertTrue(program.contains("hasType(name, \"void_reclaimer:cargo_railgun\")") && program.contains("hasType(name, \"void_reclaimer:railgun_catcher\")"),
                "it finds a gun and a Catcher by their block entities' types");
        assertTrue(read("src/main/java/com/voidreclaimer/registry/ModBlocks.java").contains("\"cargo_railgun\"") && read("src/main/java/com/voidreclaimer/registry/ModBlocks.java").contains("\"railgun_catcher\""),
                "the two types are the blocks' own names");
        Set<String> called = all(Pattern.compile("\\b(?:gun|peripheral\\.wrap\\(name\\))\\.(\\w+)"), program);
        assertTrue(called.containsAll(Set.of("fire", "canFire", "getTarget", "listen", "stopListening")), "the pattern still finds the program's railgun calls: " + called);
        assertSubset(called, offered(CC + "RailgunPeripheral.java"), "dispatch.lua calls what a railgun lacks");
    }

    @Test
    void dispatchAsksTheGunItsTargetBeforeTheShotNotBetweenTheShotAndTheWaitForTheCrate() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/dispatch.lua");
        // A call to a block waits for the next tick, and CC drops an event that comes while it waits: a crate that lands within a tick or two
        // of the shot (a Catcher a few blocks off) was never heard when the target was asked after the shot (found by a real computer, dispatch-gt).
        int target = program.indexOf("gun.getTarget()");
        int fire = program.indexOf("gun.fire()");
        int waiting = program.indexOf("landing()", fire);
        assertTrue(target >= 0 && fire >= 0 && waiting >= 0, "the pattern still finds the target, the shot and the wait");
        assertTrue(target < fire, "the target is asked after the shot");
        String between = program.substring(fire + "gun.fire()".length(), waiting);
        assertTrue(!between.contains("gun.") && !between.contains("peripheral.") && !between.contains("sleep("),
                "a call to a block or a sleep stands between the shot and the wait: " + between);
    }

    @Test
    void dispatchKnowsEveryReasonAGunGivesAndReadsOnlyTheTargetKeysItHas() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/7/dispatch.lua");
        Set<String> reasons = all(Pattern.compile("(?m)^  (\\w+) = \""), program);
        assertEquals(Set.of("empty", "no_target", "out_of_range", "no_energy", "reloading", "refused"), reasons, "the pattern still finds the program's reasons");
        String gun = read("src/main/java/com/voidreclaimer/railgun/CargoRailgunBlockEntity.java");
        for (String reason : reasons) {
            assertTrue(gun.contains("\"" + reason + "\""), "a Cargo Railgun never says " + reason);
        }
        Set<String> keys = all(Pattern.compile("\\btarget\\.(\\w+)"), program);
        assertEquals(Set.of("x", "y", "z"), keys, "the pattern still finds the program's target keys");
        String peripheral = read(CC + "RailgunPeripheral.java");
        assertTrue(peripheral.contains("\"x\"") && peripheral.contains("\"y\"") && peripheral.contains("\"z\""), "getTarget gives x, y and z");
        assertTrue(read(CC + "CCEventBridge.java").contains("\"vr_railgun_arrived\"") && program.contains("\"vr_railgun_arrived\""), "the Catcher's arrival event is the one the bridge sends");
    }

    @Test
    void orbitKeeperIsOnTheMindKindFromItsThirdLogTheWatch() {
        FoundScripts.Script keeper = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/mind/3/orbit-keeper.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "mind"), keeper.kind());
        assertEquals(3, keeper.order(), "log 3 of the mind kind is Watch, which the program's comment names");
    }

    @Test
    void orbitKeeperFindsTheHelmByItsRealTypeAndCallsOnlyWhatItOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/mind/3/orbit-keeper.lua");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:helm\")") && read(CC + "HelmPeripheral.java").contains("VoidReclaimer.id(\"helm\").toString()"), "the Helm's type is void_reclaimer:helm");
        Set<String> called = all(Pattern.compile("\\bhelm\\.(\\w+)"), program);
        assertTrue(called.containsAll(Set.of("getOrbit", "getVelocity", "setInput", "setDampener", "faceVelocity", "clearAutopilot", "clearInput", "hasControl", "isParked")),
                "the pattern still finds the program's Helm calls: " + called);
        assertSubset(called, offered(CC + "HelmPeripheral.java"), "orbit-keeper.lua calls what a Helm lacks");
    }

    @Test
    void orbitKeeperReadsOnlyKeysTheOrbitAndTheHelmTablesHave() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/mind/3/orbit-keeper.lua");
        Set<String> orbit = all(Pattern.compile("\\b(?:o|now)\\.(\\w+)"), program);
        assertTrue(orbit.containsAll(Set.of("kind", "edge", "bound", "radialSpeed", "periapsis", "apoapsis", "period", "semiMajorAxis", "distance", "speed", "escapeSpeed")),
                "the pattern still finds the program's orbit keys: " + orbit);
        assertSubset(orbit, all(Pattern.compile("out\\.put\\(\"(\\w+)\""), read(CC + "OrbitReadings.java")), "orbit-keeper.lua reads keys the Helm's orbit table lacks");
        assertEquals(Set.of("speed", "surge"), all(Pattern.compile("\\bv\\.(\\w+)"), program), "the pattern still finds the program's velocity keys");
        String helm = read(CC + "HelmPeripheral.java");
        assertTrue(helm.contains("{\"surge\", \"sway\", \"heave\"}") && helm.contains("out.put(\"speed\""), "getVelocity gives surge and speed");
        assertTrue(helm.contains("out.put(\"fuel\"") && helm.contains("out.put(\"energy\"") && helm.contains("\"forward\""), "getSupplies gives fuel and energy, getTranslation forward");
    }

    @Test
    void furnacesIsOnTheShipKindFromItsSecondLogTheFurnaces() {
        FoundScripts.Script furnaces = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/2/furnaces.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), furnaces.kind());
        assertEquals(2, furnaces.order(), "log 2 of the ship kind is The Furnaces, which the program's comment names");
    }

    @Test
    void furnacesFindsEachMachineByItsRealTypeAndCallsOnlyWhatThatMachineOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/2/furnaces.lua");
        String entities = read("src/main/java/com/voidreclaimer/registry/ModBlockEntities.java");
        for (String type : List.of("cloud_siphon", "electrolyzer", "spinner")) {
            assertTrue(program.contains("\"void_reclaimer:" + type + "\""), "it finds a " + type + " by type");
            assertTrue(entities.contains("BLOCK_ENTITIES.register(\"" + type + "\""), "the block entity, which names the peripheral's type, is void_reclaimer:" + type);
        }
        assertTrue(program.contains("\"void_reclaimer:holo_projector\"") && read(CC + "HoloPeripheral.java").contains("setLines"), "it writes the board with the projector's setLines");
        Set<String> called = all(Pattern.compile("\\bdevice\\.(\\w+)\\("), program);
        assertEquals(Set.of("getSpeed", "getDensity", "getItems", "getProgress"), called, "the pattern still finds the program's machine calls");
        String machines = read(CC + "MachinePeripheral.java");
        for (String machine : List.of("CloudSiphonBlockEntity", "ElectrolyzerBlockEntity", "SpinnerBlockEntity")) {
            Set<String> offers = all(Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\(" + machine + " "), machines);
            assertTrue(offers.contains("getSpeed"), "a " + machine + " gives its shaft's speed: " + offers);
        }
        assertSubset(Set.of("getDensity", "getItems"), all(Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\(CloudSiphonBlockEntity "), machines), "a Cloud Siphon lacks what furnaces.lua calls on it");
        for (String machine : List.of("ElectrolyzerBlockEntity", "SpinnerBlockEntity")) {
            assertSubset(Set.of("getProgress"), all(Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\(" + machine + " "), machines), "a " + machine + " lacks what furnaces.lua calls on it");
        }
    }

    @Test
    void furnacesReadsOnlyTheItemKeyTheSiphonsItemsHave() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/2/furnaces.lua");
        assertEquals(Set.of("count"), all(Pattern.compile("\\bitem\\.(\\w+)"), program), "the pattern still finds the program's item keys");
        assertTrue(read(LuaFunctionSources.FUNCTIONS + "/LuaValues.java").contains("item.put(\"count\""), "an item in getItems has a count");
    }

    @Test
    void bridgeIsOnTheShipKindFromItsFifthLogTheLotsBesideSquare() {
        FoundScripts.Script bridge = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/5/bridge.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), bridge.kind());
        assertEquals(5, bridge.order(), "log 5 of the ship kind is The Lots, which the program's comment names");
    }

    @Test
    void bridgeOnlyReadsTheHelmAndCallsOnlyWhatTheHelmAndTheProjectorOffer() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/5/bridge.lua");
        String helmSource = read(CC + "HelmPeripheral.java");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:helm\")") && helmSource.contains("VoidReclaimer.id(\"helm\").toString()"), "the Helm's type is void_reclaimer:helm");
        assertTrue(program.contains("peripheral.find(\"void_reclaimer:holo_projector\")") && read(CC + "HoloPeripheral.java").contains("VoidReclaimer.id(\"holo_projector\").toString()"), "the Holo Projector's type");
        Set<String> called = all(Pattern.compile("\\bhelm\\.(\\w+)"), program);
        assertTrue(called.containsAll(Set.of("isOnShip", "isDocked", "getDockedTo", "getPilot", "getInput", "isHoldingAfterScriptLoss", "isParked", "getVesselName",
                        "getVelocity", "getAttitude", "getThrusterCount", "getSupplies", "getG", "getAutopilot", "getBlackHoles", "getOrbit", "getApproach")),
                "the pattern still finds the program's Helm calls: " + called);
        assertSubset(called, offered(CC + "HelmPeripheral.java"), "bridge.lua calls what a Helm lacks");
        assertTrue(called.stream().allMatch(name -> name.startsWith("get") || name.startsWith("is")),
                "the board only reads: it never sets, clears, listens or flies, so a pilot, an autopilot or another program keeps the Helm: " + called);
        Set<String> board = all(Pattern.compile("\\bboard\\.(\\w+)"), program);
        assertEquals(Set.of("getSize", "setLines"), board, "the pattern still finds the program's projector calls");
        assertSubset(board, offered(CC + "HoloPeripheral.java"), "bridge.lua calls what a Holo Projector lacks");
    }

    @Test
    void bridgeReadsOnlyKeysTheHelmsTablesHave() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/5/bridge.lua");
        Set<String> given = all(Pattern.compile("(?:out|row)\\.put\\(\"(\\w+)\""), read(CC + "HelmPeripheral.java"));
        given.addAll(all(Pattern.compile("out\\.put\\(\"(\\w+)\""), read(CC + "OrbitReadings.java")));
        given.addAll(all(Pattern.compile("\\{\"pitch\", \"roll\", \"(heading)\"\\}"), read(CC + "HelmPeripheral.java"))); // getAttitude names its keys in an array
        assertTrue(read(CC + "HelmPeripheral.java").contains("new String[] {\"reading\", \"load\", \"limit\"}"), "getG names its three keys in an array");
        given.addAll(Set.of("reading", "load", "limit")); // getG too
        Map<String, Set<String>> keys = Map.of(
                "speed", Set.of("speed"),
                "attitude", Set.of("heading"),
                "have", Set.of("fuel", "fuelCapacity", "energy", "energyCapacity"),
                "command", Set.of("command", "x", "y", "z"),
                "hole", Set.of("distance", "kind", "reach"),
                "now", Set.of("bound", "period", "radialSpeed", "periapsis", "edge"),
                "way", Set.of("station", "distance", "ready", "powered", "faceClear"),
                "g", Set.of("reading", "load", "limit"));
        for (Map.Entry<String, Set<String>> table : keys.entrySet()) {
            assertEquals(table.getValue(), all(Pattern.compile("\\b" + table.getKey() + "\\.(\\w+)"), program), "the pattern still finds the keys bridge.lua reads from " + table.getKey());
            assertSubset(table.getValue(), given, "bridge.lua reads keys a Helm's " + table.getKey() + " table lacks");
        }
        String helm = read(CC + "HelmPeripheral.java");
        assertTrue(helm.contains("{\"pitch\", \"roll\", \"heading\"}") && helm.contains("out.put(\"speed\""), "getAttitude gives heading and getVelocity gives speed");
    }

    @Test
    void bridgeCallsOnlyWhatTheVrModuleHasAndTheModuleIsInTheRomWhereRequireLooksForIt() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/5/bridge.lua");
        String module = read("src/main/resources/data/computercraft/lua/rom/modules/main/vr.lua");
        assertTrue(program.contains("require \"vr\""), "bridge.lua loads the library by the name a program uses");
        Set<String> used = all(Pattern.compile("\\bvr\\.(\\w+)"), program);
        assertTrue(used.containsAll(Set.of("plural", "group", "howLong", "percent")), "the pattern still finds the library calls: " + used);
        assertSubset(used, all(Pattern.compile("function vr\\.(\\w+)\\("), module), "bridge.lua calls what the vr module lacks");
    }

    @Test
    void shortIsOnTheShipKindBesideTheCountFromTheCountLog() {
        FoundScripts.Script shortOf = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/1/short.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), shortOf.kind());
        assertEquals(1, shortOf.order(), "log 1 of the ship kind is The Count, which the program's comment names");
    }

    @Test
    void shortFindsInventoriesByCcsOwnTypeAndCallsOnlyWhatAnInventoryOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/1/short.lua");
        assertTrue(program.contains("peripheral.find(\"inventory\")"), "it finds every chest and other inventory by CC's own generic type");
        // CC's own inventory peripheral is in a jar the unit tests do not load, so these are its documented methods and stack keys, by name
        Set<String> called = all(Pattern.compile("\\bstore\\.(\\w+)"), program);
        assertEquals(Set.of("list"), called, "the program asks an inventory for what it holds, and nothing else");
        assertSubset(called, Set.of("size", "list", "getItemDetail", "getItemLimit", "pushItems", "pullItems"), "short.lua calls what an inventory lacks");
        assertEquals(Set.of("name", "count"), all(Pattern.compile("\\bstack\\.(\\w+)"), program), "a stack in list() has a name and a count");
    }

    @Test
    void shareIsOnTheShipKindBesideSquareFromTheLotsLog() {
        FoundScripts.Script share = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/ship/5/share.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship"), share.kind());
        assertEquals(5, share.order(), "log 5 of the ship kind is The Lots, which the program's comment names");
    }

    @Test
    void shareFindsInventoriesByCcsOwnTypeAndCallsOnlyWhatAnInventoryOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/ship/5/share.lua");
        assertTrue(program.contains("peripheral.find(\"inventory\")"), "it finds every chest and other inventory by CC's own generic type");
        Set<String> called = all(Pattern.compile("\\bstore\\.(\\w+)"), program);
        assertEquals(Set.of("list"), called, "the program asks an inventory for what it holds, and nothing else");
        assertSubset(called, Set.of("size", "list", "getItemDetail", "getItemLimit", "pushItems", "pullItems"), "share.lua calls what an inventory lacks");
        assertEquals(Set.of("name", "count"), all(Pattern.compile("\\bstack\\.(\\w+)"), program), "a stack in list() has a name and a count");
    }

    @Test
    void stockIsOnTheMindKindBesideRollCallFromTheHandoverLog() {
        FoundScripts.Script stock = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/void_reclaimer/mind/2/stock.lua")).orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "mind"), stock.kind());
        assertEquals(2, stock.order(), "log 2 of the mind kind is Handover, which the program's comment names");
    }

    @Test
    void stockFindsInventoriesByCcsOwnTypeAndCallsOnlyWhatAnInventoryOffers() throws IOException {
        String program = read(SCRIPTS + "void_reclaimer/mind/2/stock.lua");
        assertTrue(program.contains("peripheral.find(\"inventory\")"), "it finds every chest and other inventory by CC's own generic type");
        Set<String> called = all(Pattern.compile("\\bstore\\.(\\w+)"), program);
        assertEquals(Set.of("size", "list"), called, "the program asks an inventory how many slots it has and what it holds, and nothing else");
        assertSubset(called, Set.of("size", "list", "getItemDetail", "getItemLimit", "pushItems", "pullItems"), "stock.lua calls what an inventory lacks");
        assertEquals(Set.of("name", "count"), all(Pattern.compile("\\bstack\\.(\\w+)"), program), "a stack in list() has a name and a count");
    }
}
