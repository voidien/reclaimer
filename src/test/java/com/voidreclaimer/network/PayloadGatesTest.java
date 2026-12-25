package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every client-to-server payload is gated against a client that spams or lies, or says why it needs no gate (payload-gate-lint). A LAN
 * guest's client can send any payload at any rate, so a new {@code playToServer} line in {@link ModPayloads} must either reach a gate
 * token in its server handler, or in a method of the same file the handler calls straight, or be listed in {@link #NO_GATE} with a
 * reason. A gate token is a call of {@code ImpactReports}' per-tick gate, of {@code ControlSettingPayload.spend} (the shared write
 * budget), or of an {@code AskLimit} or {@code AskLimit.Budget} field's {@code ask}/{@code take} in a file that declares one. This reads the
 * source, so it is a net, not a proof: a gate in another file is a reason on the list.
 */
class PayloadGatesTest {
    private static final Path SOURCES = root().resolve("src/main/java");
    private static final Path REGISTRY = SOURCES.resolve("com/voidreclaimer/network/ModPayloads.java");

    /** Payloads with no gate token, each with why a spamming or lying client gains nothing. */
    static final Map<String, String> NO_GATE = Map.ofEntries(
            Map.entry("DisplayPointPayload", "rate-limited in marks/display/DisplayPoints.allow (5 looks and 5 clicks a second a player), and every look or click is checked against the server's own scene and look before a computer hears it"),
            Map.entry("BalanceViewPayload", "sets one flag in a set by the player's id; the sends stay at BalanceSync's fixed rate, Mk II gated, however often it comes"),
            Map.entry("ProbeAimPayload", "acts only through the Probe menu open at that launcher, checked with stillValid; spectators refused"),
            Map.entry("FabricatorActionPayload", "acts only through the Fabricator menu open at that block, checked with stillValid; spectators refused"),
            Map.entry("FabricatorStorageActionPayload", "acts only through the Fabricator menu open at that block; the menu's own storage rules apply"),
            Map.entry("FabricatorPatternPayload", "acts only through the Fabricator menu open at that block, checked with stillValid; spectators refused"),
            Map.entry("StationSharePayload", "acts only through the station menu open at that block, checked with stillValid, for its builder or an op; spectators refused"),
            Map.entry("ThrustInputPayload", "flight input, one latest value kept; speed is validated against body stats by ServerFlightHandler"),
            Map.entry("GForcePayload", "a reported pull, capped by GForce.mostReported for the body's own thrust and ignored after a server move"),
            Map.entry("BodyHeadingPayload", "the latest heading only: non-finite angles dropped, the turn rate capped by BodyTurning.rate"),
            Map.entry("PilotInputPayload", "helm input, one latest value kept; the Helm reads it only from its seated pilot"),
            Map.entry("PilotMousePayload", "each delta clamped to PilotMouse.MOST; the Helm takes and clears the sum each tick"),
            Map.entry("CarveBrushPayload", "sets a fixed enum on the Plate Carver in the player's own hand, if one is there; what a click then cuts is checked at the click"),
            Map.entry("CarvePatternPayload", "picks or forgets one of the at most 8 patterns of the Plate Carver in the player's own hand, the index checked against the ones it has; spectators refused"),
            Map.entry("MarkingPayload", "sets the player's own choice from a fixed set by name, a name of none ignored; what a click then puts on is checked at the click"),
            Map.entry("DomeWidthPayload", "sets a width DomeShape.fits allows on the Dome Builder in the player's own hand, if one is there; spectators refused; what a click then builds is checked at the click"),
            Map.entry("PlateShapePayload", "sets the player's own choice from a fixed enum; a reshape is one block change a message, as vanilla's use packet is, and Reshape.at checks the held plate, the reach and MayBuild"),
            Map.entry("PickDampenerFramePayload", "sets only the player's own transient frame; DampenerPick.pick looks the vessel up and refuses one gone or past flight.dampenerPickRange, so a lying client gets only a frame it could have aimed at"),
            Map.entry("ToggleFlightSettingPayload", "flips one of the player's own settings from a fixed enum; the creative one checks creative, helm ones need the Helm"),
            Map.entry("SensorPulsePayload", "SensorPulse.pulse keeps a cooldown (nextPulseTick) and charges energy"),
            Map.entry("ReplicatorActionPayload", "the player's own virtual replicator: job indexes bounded by ReplicatorData.MAX_JOBS, every job paid in dust"),
            Map.entry("DesignsSeenPayload", "the codec caps the list at NewDesigns.MAX_SEEN; only marks the player's own designs seen"),
            Map.entry("OpenInventoryPayload", "opens the player's own body inventory menu, nothing else"),
            Map.entry("NaniteRangePayload", "sets the player's own active tool's range, clamped by NaniteTargeting.clampRange"),
            Map.entry("WakerHoldPayload", "one held flag on the player; Wakers asks for the pack, the hands, the energy, the wreck and its distance itself, once a tick, and a press gets one answer"),
            Map.entry("TetherRecallPayload", "one held flag on the player's own tether"),
            Map.entry("CoreActionPayload", "BackupCores checks reach (canInteractWithBlock) and ownership; a charge costs dust and stops at MAX_CHARGES"),
            Map.entry("RespawnChoicePayload", "picks among the player's own listed Backup Cores and shells, checked there"),
            Map.entry("BodyActionPayload", "edits the player's own body from its own inventory, Bodies checking slots and parts; each tool keeps its own cooldown"),
            Map.entry("OrderShellPayload", "the seat must be there and in reach, or the body carry an uplink; ShellOrders checks the rest"),
            Map.entry("OpenUplinkPayload", "shows a picker of the player's own shells"),
            Map.entry("SeparateBodyPayload", "acts on the player's own docking state; Links checks it"),
            Map.entry("UnlinkPayload", "asks to wake the player's own body; Links.requestWake checks the link"),
            Map.entry("PickShellPayload", "the seat must be there and in reach; the link makes the rest of the checks"),
            Map.entry("OpenFarScreenPayload", "FarMenus.open checks the place against the far-screen rules and refuses otherwise"),
            Map.entry("AskJumpListPayload", "the answer is built from the asker's own marks (capped by jump_most_marks) and cores, a drive only within DRIVE_REACH, sent to the asker only"),
            Map.entry("ChooseJumpPayload", "JumpList.choose lets only the seated pilot start a jump; spectators refused"),
            Map.entry("MarkJumpPayload", "the codec caps the name; JumpMarks caps the mark count at jump_most_marks; spectators refused"),
            Map.entry("HopShellPayload", "HopPicker.pick checks the shell is the player's own and linked"),
            Map.entry("RecoverShellPayload", "the seat must be there and in reach, or the body carry an uplink; ShellRecovery checks the rest"),
            Map.entry("HeldMovePayload", "movement in a ship's hold, like vanilla's move packet: non-finite dropped, a wrong ship or up corrected (Holds.acceptMove)"),
            Map.entry("RelicScanPayload", "RelicScanner.ping keeps an item cooldown and charges energy"));

    private static final Pattern REGISTERED = Pattern.compile("playToServer\\(\\s*(\\w+)\\.TYPE\\s*,[^;]*?(\\w+)::(\\w+)\\s*\\)\\s*;");
    private static final Pattern CALL = Pattern.compile("(?<![\\w.])(?:payload\\.)?(\\w+)\\s*\\(");
    private static final Pattern GATE = Pattern.compile("\\bImpactReports\\.\\w+\\s*\\(|(?<![\\w])(?:ControlSettingPayload\\.)?spend\\s*\\(");
    private static final Pattern LIMIT_GATE = Pattern.compile("\\b[A-Z_]+\\.(?:ask|take)\\s*\\(");

    @Test
    void everyServerPayloadIsGatedOrListed() throws IOException {
        Map<String, String> registered = registered(Files.readString(REGISTRY));
        assertTrue(registered.size() > 30, "found only " + registered.size() + " playToServer payloads: the pattern no longer matches ModPayloads");
        Map<String, Path> files = sourceFiles();
        List<String> problems = new ArrayList<>();
        Set<String> gated = new TreeSet<>();
        for (Map.Entry<String, String> entry : registered.entrySet()) {
            String payload = entry.getKey();
            Path file = files.get(payload);
            if (file == null) {
                problems.add(payload + ": no source file declares it");
                continue;
            }
            boolean hasGate = gated(Files.readString(file), entry.getValue());
            if (hasGate) {
                gated.add(payload);
                if (NO_GATE.containsKey(payload)) {
                    problems.add(payload + ": gated now, so take it off PayloadGatesTest.NO_GATE");
                }
            } else if (!NO_GATE.containsKey(payload)) {
                problems.add(payload + ": a playToServer payload whose handler reaches no gate (AskLimit, ImpactReports, spend); gate it, or add it"
                        + " to PayloadGatesTest.NO_GATE with why a spamming or lying client gains nothing");
            }
        }
        for (String listed : new TreeSet<>(NO_GATE.keySet())) {
            if (!registered.containsKey(listed)) {
                problems.add(listed + ": in PayloadGatesTest.NO_GATE but no longer registered with playToServer; take it off the list");
            }
        }
        assertEquals(List.of(), problems, "gated: " + gated);
    }

    @Test
    void theGateCheckSeesAGateOneCallDeep() {
        String source = """
                public record AskPayload() {
                    private static final AskLimit LIMIT = new AskLimit(10);
                    static void handle(AskPayload payload, IPayloadContext context) {
                        if (context.player() instanceof ServerPlayer player) {
                            ask(player);
                        }
                    }
                    static void ask(ServerPlayer player) {
                        if (LIMIT.ask(player.getUUID(), 0)) {
                            send(player);
                        }
                    }
                }
                """;
        assertTrue(gated(source, "handle"));
        assertTrue(!gated(source.replace("LIMIT.ask(", "LIMIT.holds("), "handle"), "a limit only read is no gate");
        assertTrue(!gated(source.replace("AskLimit", "Other"), "handle"), "a LIMIT that is no AskLimit is no gate");
        assertTrue(gated(source.replace("LIMIT.ask(player.getUUID(), 0)", "ImpactReports.crash(player)").replace("AskLimit", "Other"), "handle"));
    }

    /** Each playToServer payload's simple name, mapped to its handler method's name. */
    static Map<String, String> registered(String registry) {
        Map<String, String> out = new LinkedHashMap<>();
        Matcher matcher = REGISTERED.matcher(registry);
        while (matcher.find()) {
            out.put(matcher.group(1), matcher.group(3));
        }
        return out;
    }

    /** Whether the handler, or a method of the same source it calls straight, holds a gate token. */
    static boolean gated(String source, String handler) {
        String body = method(source, handler);
        if (body == null) {
            return false;
        }
        Set<String> bodies = new LinkedHashSet<>();
        bodies.add(body);
        Matcher call = CALL.matcher(body);
        while (call.find()) {
            String name = call.group(1);
            if (!name.equals(handler)) {
                String callee = method(source, name);
                if (callee != null) {
                    bodies.add(callee);
                }
            }
        }
        boolean limits = Pattern.compile("\\bAskLimit\\b").matcher(source).find();
        for (String text : bodies) {
            if (GATE.matcher(text).find() || limits && LIMIT_GATE.matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    /** The text of each method named {@code name} declared at the type's own level (four spaces in), joined, or null for none. */
    static String method(String source, String name) {
        Pattern declared = Pattern.compile("(?m)^    (?:(?:public|private|protected|static|final|synchronized)\\s+)*[\\w<>\\[\\],.? ]+\\s+" + name
                + "\\s*\\([^;{]*\\)\\s*(?:throws [\\w., ]+)?\\{");
        Matcher matcher = declared.matcher(source);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            int end = source.indexOf("\n    }", matcher.end());
            out.append(source, matcher.start(), end < 0 ? source.length() : end).append('\n');
        }
        return out.isEmpty() ? null : out.toString();
    }

    /** The checkout's top folder: the test task runs in another folder than fastTest does. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** Every top-level type's simple name in the main sources, mapped to its file. */
    private static Map<String, Path> sourceFiles() throws IOException {
        Map<String, Path> out = new HashMap<>();
        try (Stream<Path> walk = Files.walk(SOURCES)) {
            walk.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                String name = path.getFileName().toString();
                out.putIfAbsent(name.substring(0, name.length() - ".java".length()), path);
            });
        }
        return out;
    }
}
