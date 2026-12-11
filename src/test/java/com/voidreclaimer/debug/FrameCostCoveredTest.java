package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every client path of ours that runs each frame or each client tick is timed by {@code /vrclient framecost} ({@link FrameCost}): each
 * handler of a frame or tick event, each block entity and entity renderer registered, the body's layers, the skies, every HUD layer,
 * every screen of ours, and every common tick handler that runs code on the client.
 * It reads the source, so a new one added without a probe fails here, and every name a probe uses is in {@link FrameCost#COVERED}.
 */
class FrameCostCoveredTest {
    private static final Path ROOT = root();
    private static final Path MAIN = ROOT.resolve("src/main/java");
    private static final Path CLIENT = MAIN.resolve("com/voidreclaimer/VoidReclaimerClient.java");
    /** A probe's end, with the name it is counted under: {@code FrameCost.end(FrameCost.NAME, started)}. */
    private static final Pattern NAMED_END = Pattern.compile("FrameCost\\.end\\((?:com\\.voidreclaimer\\.debug\\.)?FrameCost\\.(\\w+),");

    /**
     * The events fired once a frame (or once for each layer, entity or tooltip drawn in it; an item's tooltip lines are built each frame
     * it shows) or once a client tick.
     */
    private static final Pattern PER_FRAME_EVENT = Pattern.compile("(?:[\\w.]*\\.)?(RenderLevelStageEvent|RenderFrameEvent\\.\\w+|RenderGuiEvent\\.\\w+"
            + "|RenderGuiLayerEvent\\.\\w+|ViewportEvent\\.\\w+|ComputeFovModifierEvent|CalculateDetachedCameraDistanceEvent|CalculatePlayerTurnEvent"
            + "|RenderHandEvent|RenderArmEvent|RenderPlayerEvent\\.\\w+|RenderLivingEvent\\.\\w+|RenderNameTagEvent|RenderHighlightEvent\\.\\w+"
            + "|RenderItemInFrameEvent|CustomizeGuiOverlayEvent\\.\\w+|ScreenEvent\\.Render\\.\\w+|ScreenEvent\\.BackgroundRendered"
            + "|ContainerScreenEvent\\.Render\\.\\w+|ClientTickEvent\\.\\w+|MovementInputUpdateEvent|RenderTooltipEvent\\.\\w+"
            + "|ItemTooltipEvent)\\b.*");
    /** A handler and the event it takes: the annotation, then (past any other annotations) the method's name and its first parameter. */
    private static final Pattern HANDLER = Pattern.compile("@SubscribeEvent\\b(?:(?!@SubscribeEvent).)*?\\bvoid (\\w+)\\(([^)]*)\\)\\s*\\{", Pattern.DOTALL);
    /** Handlers that are not timed, with why: the frame cost's own frame boundary. */
    private static final Set<String> NOT_TIMED = Set.of("FrameCostClient#onFrameStart");
    /** Renderers registered that are not ours to time: vanilla's renderer that draws nothing. */
    private static final Set<String> NOT_OURS = Set.of("NoopRenderer");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static Map<Path, String> sources() throws IOException {
        Map<Path, String> out = new HashMap<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                out.put(file, Files.readString(file));
            }
        }
        return out;
    }

    /** The text of a block from its opening brace at {@code open} to its matching close. */
    private static String block(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return text.substring(open, i + 1);
            }
        }
        throw new IllegalStateException("no end to the block at " + open);
    }

    /** Whether a method's body starts a probe and ends it under a name of {@link FrameCost}. */
    private static boolean timed(String body) {
        return body.contains("FrameCost.start()") && NAMED_END.matcher(body).find();
    }

    /**
     * The names a body's probes end under that do not carry {@code marker}: each {@code FrameCost.end(FrameCost.X, ...)} has X read by
     * reflection, so a probe copied from another class with that class's name still in it is caught.
     */
    private static List<String> namedElsewhere(String body, String marker) {
        List<String> wrong = new ArrayList<>();
        Matcher matcher = NAMED_END.matcher(body);
        while (matcher.find()) {
            String value;
            try {
                value = (String) FrameCost.class.getField(matcher.group(1)).get(null);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError("FrameCost has no public name " + matcher.group(1), e);
            }
            if (!value.contains(marker)) {
                wrong.add(matcher.group(1) + " = \"" + value + "\"");
            }
        }
        return wrong;
    }

    private static String simpleName(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - ".java".length());
    }

    /** The source of the class named {@code simple} (its own file). */
    private static String classSource(Map<Path, String> sources, String simple) {
        List<String> found = new ArrayList<>();
        sources.forEach((file, text) -> {
            if (simpleName(file).equals(simple)) {
                found.add(text);
            }
        });
        assertEquals(1, found.size(), "one source file for " + simple);
        return found.get(0);
    }

    /** The body of the method {@code name} the class overrides, or null when it has none. */
    private static String overridden(String source, String name) {
        Matcher matcher = Pattern.compile("@Override\\s*\\n\\s*(?:public |protected )[\\w.<>]+ " + name + "\\(").matcher(source);
        if (!matcher.find()) {
            return null;
        }
        return block(source, source.indexOf('{', matcher.end()));
    }

    @Test
    void everyHandlerOfAFrameOrTickEventIsTimed() throws IOException {
        Set<String> found = new TreeSet<>();
        Set<String> missing = new TreeSet<>();
        for (Map.Entry<Path, String> source : sources().entrySet()) {
            String text = source.getValue();
            Matcher matcher = HANDLER.matcher(text);
            while (matcher.find()) {
                String parameter = matcher.group(2).trim();
                if (!PER_FRAME_EVENT.matcher(parameter).matches()) {
                    continue;
                }
                String name = simpleName(source.getKey()) + "#" + matcher.group(1);
                found.add(name);
                if (!NOT_TIMED.contains(name) && !timed(block(text, matcher.end() - 1))) {
                    missing.add(name);
                }
            }
        }
        assertTrue(found.size() > 70 && found.contains("TankTooltips#onTooltip") && found.contains("ClientNaniteController#onTooltip"),
                "the scan found only " + found + ", so it has stopped working");
        assertTrue(found.containsAll(NOT_TIMED), "a handler said not to be timed is gone: " + NOT_TIMED);
        assertEquals(Set.of(), missing, "handlers of a frame or tick event with no FrameCost probe (call FrameCost.start() first and"
                + " FrameCost.end(FrameCost.NAME, started) last, NAME in FrameCost.COVERED)");
    }

    @Test
    void everyRendererRegisteredIsTimed() throws IOException {
        Map<Path, String> sources = sources();
        String client = sources.get(CLIENT);
        Matcher matcher = Pattern.compile("register(?:Block)?EntityRenderer\\(([^;]*)\\);").matcher(client);
        Set<String> renderers = new TreeSet<>();
        List<String> notClasses = new ArrayList<>();
        while (matcher.find()) {
            Matcher made = Pattern.compile(",\\s*(?:[\\w.]+\\.)?(\\w+)::new\\s*$").matcher(matcher.group(1));
            if (made.find()) {
                renderers.add(made.group(1));
            } else {
                notClasses.add(matcher.group(1));
            }
        }
        assertEquals(List.of(), notClasses, "register a renderer as a class of ours (X::new), so this test can see it is timed");
        Set<String> elsewhere = new TreeSet<>();
        sources.forEach((file, text) -> {
            if (!file.equals(CLIENT) && Pattern.compile("register(?:Block)?EntityRenderer\\(|BlockEntityRenderers\\.register\\(|EntityRenderers\\.register\\(")
                    .matcher(text).find()) {
                elsewhere.add(simpleName(file));
            }
        });
        assertEquals(Set.of(), elsewhere, "renderers are registered only in VoidReclaimerClient, where this test reads them");
        assertTrue(renderers.size() >= 15, "the scan found only " + renderers + ", so it has stopped working");
        Set<String> missing = new TreeSet<>();
        for (String renderer : renderers) {
            if (NOT_OURS.contains(renderer)) {
                continue;
            }
            String source = classSource(sources, renderer);
            String render = overridden(source, "render");
            if (render == null) {
                render = overridden(source, "renderSafe");
            }
            if (render == null || !timed(render)) {
                missing.add(renderer);
            }
        }
        assertEquals(Set.of(), missing, "renderers whose render (or Create's renderSafe) has no FrameCost probe");
    }

    @Test
    void theBodysLayersAndTheSkiesAreTimed() throws IOException {
        Map<Path, String> sources = sources();
        Set<String> layers = new TreeSet<>();
        Set<String> skies = new TreeSet<>();
        sources.forEach((file, text) -> {
            Matcher layer = Pattern.compile("addRenderLayer\\(new (\\w+)\\(").matcher(text);
            while (layer.find()) {
                layers.add(layer.group(1));
            }
            if (text.contains("extends DimensionSpecialEffects")) {
                skies.add(simpleName(file));
            }
        });
        assertTrue(layers.contains("BodyPartsLayer"), "the scan found only " + layers + ", so it has stopped working");
        assertTrue(skies.size() >= 2, "the scan found only " + skies + ", so it has stopped working");
        Set<String> missing = new TreeSet<>();
        for (String layer : layers) {
            String body = overridden(classSource(sources, layer), "renderForBone");
            String whole = overridden(classSource(sources, layer), "render");
            if ((body == null || !timed(body)) && (whole == null || !timed(whole))) {
                missing.add(layer);
            }
        }
        for (String sky : skies) {
            String body = overridden(classSource(sources, sky), "renderSky");
            if (body == null || !timed(body)) {
                missing.add(sky);
            }
        }
        assertEquals(Set.of(), missing, "GeckoLib render layers and skies with no FrameCost probe");
    }

    @Test
    void everyHudLayerIsRegisteredTimed() throws IOException {
        Map<Path, String> sources = sources();
        Set<String> users = new TreeSet<>();
        sources.forEach((file, text) -> {
            if (text.contains("RegisterGuiLayersEvent")) {
                users.add(simpleName(file));
            }
        });
        assertEquals(Set.of("FrameCostClient", "VoidReclaimerClient"), users,
                "HUD layers are registered only in VoidReclaimerClient.onRegisterGuiLayers, through FrameCostClient's timed event");
        String client = sources.get(CLIENT);
        Matcher method = Pattern.compile("void onRegisterGuiLayers\\(RegisterGuiLayersEvent (\\w+)\\)\\s*\\{").matcher(client);
        assertTrue(method.find(), "onRegisterGuiLayers takes the event");
        String body = block(client, method.end() - 1);
        String raw = method.group(1);
        Matcher uses = Pattern.compile("\\b" + raw + "\\b").matcher(body);
        int count = 0;
        while (uses.find()) {
            count++;
        }
        assertEquals(1, count, "the event itself is used once, to wrap it: every layer goes through the timed one");
        assertTrue(body.contains("FrameCostClient.timed(" + raw + ")"), "the event is wrapped by FrameCostClient.timed");
        int layers = body.split("\\bevent\\.(?:register\\w*|replaceLayer)\\(").length - 1;
        assertTrue(layers > 25, "the scan found only " + layers + " layers, so it has stopped working");

        String wrapper = classSource(sources, "FrameCostClient");
        int start = wrapper.indexOf("public static final class Layers");
        String layersClass = block(wrapper, wrapper.indexOf('{', start));
        Matcher passes = Pattern.compile("event\\.(\\w+)\\(([^;]*)\\);").matcher(layersClass);
        int passed = 0;
        while (passes.find()) {
            passed++;
            assertTrue(passes.group(2).contains("timed(id, "), "FrameCostClient.Layers." + passes.group(1) + " hands on its layer timed");
        }
        assertEquals(5, passed, "every way RegisterGuiLayersEvent registers a layer goes through FrameCostClient.Layers");
    }

    /** A class of ours extending a screen: vanilla's {@code Screen}, {@code AbstractContainerScreen} or any other {@code ...Screen}. */
    private static final Pattern SCREEN_CLASS = Pattern.compile("\\bclass (\\w+)(?:<[^{]*?>)?\\s+extends\\s+(?:[\\w.]+\\.)?(\\w*Screen)\\b");

    @Test
    void everyScreenOfOursIsTimed() throws IOException {
        Set<String> screens = new TreeSet<>();
        Set<String> missing = new TreeSet<>();
        Set<String> anonymous = new TreeSet<>();
        Set<String> misnamed = new TreeSet<>();
        for (Map.Entry<Path, String> source : sources().entrySet()) {
            String text = source.getValue();
            Matcher matcher = SCREEN_CLASS.matcher(text);
            while (matcher.find()) {
                String name = matcher.group(1);
                screens.add(name);
                String render = overridden(block(text, text.indexOf('{', matcher.end())), "render");
                if (render == null || !timed(render)) {
                    missing.add(name);
                } else {
                    namedElsewhere(render, "/" + name + " render").forEach(wrong -> misnamed.add(name + ": " + wrong));
                }
            }
            if (Pattern.compile("new (?:[\\w.]+\\.)?\\w*Screen(?:<[^>]*>)?\\([^;{]*\\)\\s*\\{").matcher(text).find()) {
                anonymous.add(simpleName(source.getKey()));
            }
        }
        assertTrue(screens.size() >= 15 && screens.contains("ReplicatorScreen") && screens.contains("AssemblyScreen"),
                "the scan found only " + screens + ", so it has stopped working");
        assertEquals(Set.of(), anonymous, "make a screen a named class, so this test can see its render is timed");
        assertEquals(Set.of(), missing, "screens of ours whose render has no FrameCost probe (override render, call FrameCost.start() first"
                + " and FrameCost.end(FrameCost.NAME, started) last, NAME in FrameCost.COVERED)");
        assertEquals(Set.of(), misnamed, "screens whose render probe ends under a name that is not theirs (the name's value must hold"
                + " \"/ScreenClass render\", so the report puts the time on the right screen)");
    }

    /** A screen's once-a-tick methods: {@code Screen.tick}, and {@code containerTick}, which a container screen's tick calls. */
    private static final Map<String, String> SCREEN_TICKS = Map.of("tick", " tick", "containerTick", " container tick");

    /**
     * Every screen of ours that overrides {@code tick} or {@code containerTick} times it, under a name that holds
     * "/ScreenClass tick" (or "/ScreenClass container tick"), so a screen's own work once a tick is a row of its own, as its render is.
     */
    @Test
    void everyScreensTickIsTimed() throws IOException {
        Set<String> ticking = new TreeSet<>();
        Set<String> missing = new TreeSet<>();
        Set<String> misnamed = new TreeSet<>();
        for (Map.Entry<Path, String> source : sources().entrySet()) {
            String text = source.getValue();
            Matcher matcher = SCREEN_CLASS.matcher(text);
            while (matcher.find()) {
                String name = matcher.group(1);
                String screen = block(text, text.indexOf('{', matcher.end()));
                for (Map.Entry<String, String> method : SCREEN_TICKS.entrySet()) {
                    String body = overridden(screen, method.getKey());
                    if (body == null) {
                        continue;
                    }
                    String where = name + "#" + method.getKey();
                    ticking.add(where);
                    if (!timed(body)) {
                        missing.add(where);
                    } else {
                        namedElsewhere(body, "/" + name + method.getValue()).forEach(wrong -> misnamed.add(where + ": " + wrong));
                    }
                }
            }
        }
        assertTrue(ticking.containsAll(Set.of("ReplicatorScreen#tick", "PhotoModeScreen#tick", "FabricatorScreen#containerTick")),
                "the scan found only " + ticking + ", so it has stopped working");
        assertEquals(Set.of(), missing, "screens of ours whose tick or containerTick has no FrameCost probe (call FrameCost.start() first and"
                + " FrameCost.end(FrameCost.NAME, started) last, NAME in FrameCost.COVERED)");
        assertEquals(Set.of(), misnamed, "screens whose tick probe ends under a name that is not theirs (the name's value must hold"
                + " \"/ScreenClass tick\" or \"/ScreenClass container tick\")");
    }

    /**
     * The Replicator's background is a row of its own: its {@code renderBackground} times the {@code super.renderBackground} call and
     * only that, under {@link FrameCost#REPLICATOR_BACKGROUND}. Inside it Kit's backdrop is timed alone, and there is no blur (the UI
     * redo, row n1202k-ui-backdrop: the blur was 12.8 of the screen's 15.0 ms a frame).
     */
    @Test
    void theReplicatorsBackgroundIsTimedApartAndDrawsNoBlur() throws IOException {
        // The background call, and inside it Kit's backdrop alone: what the background row has beyond it is other mods'
        // ScreenEvent.BackgroundRendered listeners (JEI's overlay), so it may be neither missing nor swapped.
        String source = classSource(sources(), "ReplicatorScreen");
        assertProbedAlone(source, "renderBackground", "super.renderBackground(graphics, mouseX, mouseY, partialTick);", "REPLICATOR_BACKGROUND");
        assertProbedAlone(source, "renderMenuBackground", "Kit.backdrop(graphics, width, height);", "REPLICATOR_BACKDROP");
        String blur = overridden(source, "renderBlurredBackground");
        assertNotNull(blur, "the Replicator no longer overrides renderBlurredBackground, so vanilla blurs the world behind it again");
        assertFalse(blur.contains("super.renderBlurredBackground") || blur.contains("processBlurEffect"),
                "the Replicator blurs the world again: " + blur);
        assertFalse(overridden(source, "renderMenuBackground").contains("super.renderMenuBackground"),
                "the Replicator draws vanilla's dark menu texture under Kit's backdrop");
        List<String> names = List.of(FrameCost.REPLICATOR_SCREEN, FrameCost.REPLICATOR_BACKGROUND, FrameCost.REPLICATOR_BACKDROP);
        assertEquals(names.size(), Set.copyOf(names).size(), "the three rows have names of their own: " + names);
        for (String name : names) {
            assertTrue(name.startsWith("screen/ReplicatorScreen ") && FrameCost.COVERED.contains(name), "a covered Replicator row: " + name);
        }
        assertTrue(FrameCost.REPLICATOR_BACKGROUND.contains("BackgroundRendered") && FrameCost.REPLICATOR_BACKGROUND.contains("JEI"),
                "the background row says other mods' listeners run in it: " + FrameCost.REPLICATOR_BACKGROUND);
        assertTrue(FrameCost.REPLICATOR_BACKDROP.contains("backdrop"), "the backdrop row says which it is");
    }

    /**
     * The deep-space sky times the Dyson swarm and shell apart, inside its own row, as Ruined Earth's sky does (n1202b-dyson-sky-own-line):
     * the call alone, between a probe's start and its end as {@code DYSON_SKY}, a covered row of its own named for the sky it is in.
     */
    @Test
    void theDeepSpaceSkyTimesTheDysonSkyApart() throws IOException {
        String source = classSource(sources(), "DeepSpaceEffects");
        int at = source.indexOf("private boolean renderSkyTimed(");
        assertTrue(at >= 0, "DeepSpaceEffects draws its sky in renderSkyTimed");
        assertCallProbed("DeepSpaceEffects.renderSkyTimed", block(source, source.indexOf('{', at)),
                "DysonSky.render(sun, view, camera.getPosition(), dyson, ticks + partialTick);", "DYSON_SKY");
        assertTrue(FrameCost.COVERED.contains(FrameCost.DYSON_SKY) && !FrameCost.DYSON_SKY.equals(FrameCost.DEEP_SPACE_SKY)
                && !FrameCost.DYSON_SKY.equals(FrameCost.DYSON_EARTH_SKY) && FrameCost.DYSON_SKY.contains("DeepSpaceEffects"),
                "a covered row of its own, named for the deep-space sky: " + FrameCost.DYSON_SKY);
    }

    /** {@code method}, overridden in {@code source}, calls {@code call} with a probe started right before it and ended as {@code row} right after. */
    private static void assertProbedAlone(String source, String method, String call, String row) {
        String body = overridden(source, method);
        assertTrue(body != null, "ReplicatorScreen overrides " + method);
        assertCallProbed("ReplicatorScreen." + method, body, call, row);
    }

    /** {@code body} calls {@code call} with a probe started right before it and ended as {@code row} right after. */
    private static void assertCallProbed(String where, String body, String call, String row) {
        List<String> lines = body.lines().map(String::trim).filter(line -> !line.isEmpty() && !line.startsWith("//")).toList();
        int at = lines.indexOf(call);
        assertTrue(at > 0 && at + 1 < lines.size(), "the call is in " + where + ": " + lines);
        Matcher started = FRAME_START.matcher(lines.get(at - 1));
        assertTrue(started.matches(), "the line before " + call + " starts a probe: " + lines.get(at - 1));
        assertEquals("FrameCost.end(FrameCost." + row + ", " + started.group(1) + ");", lines.get(at + 1),
                "the line after " + call + " ends the " + row + " probe");
    }

    /** The events a common handler gets once a tick for each entity, player or level, on the client's thread as on the server's (a block's
     * break speed and harvest check: each tick the player mines). */
    private static final Pattern COMMON_TICK_EVENT = Pattern.compile("(?:[\\w.]*\\.)?(EntityTickEvent\\.\\w+|PlayerTickEvent\\.\\w+"
            + "|LevelTickEvent\\.\\w+|LivingBreatheEvent|PlayerEvent\\.BreakSpeed|PlayerEvent\\.HarvestCheck)\\b.*");
    /** The event's entity or level is the server's: {@code event.getEntity() instanceof ServerPlayer player}. */
    private static final Pattern SERVERS = Pattern.compile("event\\.get(?:Entity|Level)\\(\\) instanceof (?:[\\w.]+\\.)?Server(?:Player|Level)(?: \\w+)?");

    /** {@code condition} cut at its top-level {@code &&} and {@code ||}, each part trimmed, with the operators between them. */
    private static List<String> topLevel(String condition, List<String> operators) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int from = 0;
        for (int i = 0; i < condition.length(); i++) {
            char c = condition.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            } else if (depth == 0 && i + 1 < condition.length() && (condition.startsWith("&&", i) || condition.startsWith("||", i))) {
                parts.add(condition.substring(from, i).trim());
                operators.add(condition.substring(i, i + 2));
                from = i + 2;
                i++;
            }
        }
        parts.add(condition.substring(from).trim());
        return parts;
    }

    /**
     * Whether a handler's body leaves the client at once: its first statement is an {@code if} that either returns when the event's
     * entity or level is not the server's ({@code if (!(event.getEntity() instanceof ServerPlayer player) || ...) { return; }}), or holds
     * the whole of the rest and runs only when it is ({@code if (... && event.getLevel() instanceof ServerLevel level && ...) { ... }}).
     * Such a handler costs the client one check, so it needs no probe (a part of the condition before the server's check runs on the
     * client too: keep it a field's read, as {@code FilterHint}'s and {@code Speedway}'s are).
     */
    static boolean leavesTheClientAtOnce(String body) {
        String inner = body.substring(1, body.length() - 1).strip();
        if (!inner.startsWith("if (")) {
            return false;
        }
        int open = inner.indexOf('(');
        int depth = 0;
        int close = -1;
        for (int i = open; i < inner.length() && close < 0; i++) {
            char c = inner.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                close = i;
            }
        }
        if (close < 0) {
            return false;
        }
        List<String> operators = new ArrayList<>();
        List<String> parts = topLevel(inner.substring(open + 1, close).replaceAll("\\s+", " "), operators);
        String rest = inner.substring(close + 1).strip();
        if (operators.stream().allMatch("||"::equals)
                && parts.stream().anyMatch(part -> part.matches("!\\(\\s*" + SERVERS.pattern() + "\\s*\\)"))) {
            return rest.matches("(?s)(?:\\{\\s*return;\\s*\\}|return;).*");
        }
        if (operators.stream().allMatch("&&"::equals) && parts.stream().anyMatch(part -> SERVERS.matcher(part).matches())
                && rest.startsWith("{")) {
            return block(rest, 0).length() == rest.length();
        }
        return false;
    }

    @Test
    void everyCommonTickHandlerIsTimedOrLeavesTheClientAtOnce() throws IOException {
        Set<String> found = new TreeSet<>();
        Set<String> leave = new TreeSet<>();
        Set<String> missing = new TreeSet<>();
        Set<String> misnamed = new TreeSet<>();
        for (Map.Entry<Path, String> source : sources().entrySet()) {
            String text = source.getValue();
            Matcher matcher = HANDLER.matcher(text);
            while (matcher.find()) {
                if (!COMMON_TICK_EVENT.matcher(matcher.group(2).trim()).matches()) {
                    continue;
                }
                String name = simpleName(source.getKey()) + "#" + matcher.group(1);
                found.add(name);
                String body = block(text, matcher.end() - 1);
                if (timed(body)) {
                    String owner = simpleName(source.getKey());
                    namedElsewhere(body, "/" + owner + " ").forEach(wrong -> misnamed.add(name + ": " + wrong));
                    continue;
                }
                if (leavesTheClientAtOnce(body)) {
                    leave.add(name);
                } else {
                    missing.add(name);
                }
            }
        }
        assertTrue(found.size() > 30 && found.contains("ZeroGravity#onEntityTick") && found.contains("BodyHarm#onBreathe")
                && found.contains("ZeroGMining#onBreakSpeed") && found.contains("Drilling#onHarvestCheck"),
                "the scan found only " + found + ", so it has stopped working");
        assertTrue(leave.contains("Bodies#onPlayerTick") && leave.contains("DeathMarker#onPlayerTick") && leave.contains("FarRocks#onLevelTick"),
                "the server-only check found only " + leave + ", so it has stopped working");
        assertEquals(Set.of(), missing, "handlers of an entity, player or level tick (or a breath, a break speed or a harvest check) that run code on the client with no"
                + " FrameCost probe: call FrameCost.start() first and FrameCost.end(FrameCost.NAME, started) last (NAME in FrameCost.COVERED),"
                + " or make the first statement leave at once when the event's entity or level is not the server's");
        assertEquals(Set.of(), misnamed, "common tick handlers whose probe ends under a name that is not their class's (the name's value"
                + " must hold \"/HandlerClass \", as \"space/VoidBoundary on the client\" does)");
    }

    @Test
    void theServerOnlyCheckReadsTheFirstStatementOnly() {
        assertTrue(leavesTheClientAtOnce("{\n if (!(event.getEntity() instanceof ServerPlayer player) || x) {\n return;\n }\n work(); }"));
        assertTrue(leavesTheClientAtOnce("{ if (ready && event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) { a(); b(); } }"));
        assertTrue(!leavesTheClientAtOnce("{ if (event.getEntity() instanceof ServerPlayer player) { a(); } work(); }"),
                "work after the server's block runs on the client");
        assertTrue(!leavesTheClientAtOnce("{ if (ready || event.getEntity() instanceof ServerPlayer player) { a(); } }"),
                "an || lets the client in");
        assertTrue(!leavesTheClientAtOnce("{ if (!(event.getEntity() instanceof ServerPlayer player) && x) { return; } work(); }"),
                "an && keeps the client when x is false");
        assertTrue(!leavesTheClientAtOnce("{ if (!(event.getEntity() instanceof ServerPlayer player)) { log(); } work(); }"),
                "no return");
        assertTrue(!leavesTheClientAtOnce("{ Entity entity = event.getEntity(); if (entity.level().isClientSide()) { return; } }"),
                "only the first statement counts");
    }

    /** A call of the held travel in game code (not a GameTest's direct call, which nothing should time). */
    private static final Pattern HELD_TRAVEL_CALL = Pattern.compile("\\bHolds\\.travel\\(");
    private static final Pattern FRAME_START = Pattern.compile("long (\\w+) = (?:com\\.voidreclaimer\\.debug\\.)?FrameCost\\.start\\(\\);");

    /**
     * A held player's own move in its frame runs on its client, from {@code LivingEntityTravelMixin}, where {@code debug tickcost} cannot
     * see it: every call of {@code Holds.travel} in game code is the statement right inside a frame cost probe that ends under
     * {@link FrameCost#HELD_TRAVEL_ON_CLIENT}, so the row times that call and nothing else.
     */
    @Test
    void theHeldTravelIsTimedOnTheClientRightAroundItsCall() throws IOException {
        List<String> calls = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        Pattern end = Pattern.compile("(?:com\\.voidreclaimer\\.debug\\.)?FrameCost\\.end\\((?:com\\.voidreclaimer\\.debug\\.)?FrameCost\\.HELD_TRAVEL_ON_CLIENT, (\\w+)\\);");
        for (Map.Entry<Path, String> source : sources().entrySet()) {
            if (source.getKey().toString().contains("/gametest/")) {
                continue;
            }
            List<String> lines = source.getValue().lines().map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("//") && !line.startsWith("*")).toList();
            for (int i = 0; i < lines.size(); i++) {
                if (!HELD_TRAVEL_CALL.matcher(lines.get(i)).find()) {
                    continue;
                }
                String where = simpleName(source.getKey()) + ": " + lines.get(i);
                calls.add(where);
                Matcher started = i > 0 ? FRAME_START.matcher(lines.get(i - 1)) : null;
                Matcher ended = i + 1 < lines.size() ? end.matcher(lines.get(i + 1)) : null;
                if (started == null || !started.matches() || ended == null || !ended.matches() || !started.group(1).equals(ended.group(1))) {
                    wrong.add(where);
                }
            }
        }
        assertEquals(List.of("LivingEntityTravelMixin: com.voidreclaimer.space.hold.Holds.travel(self);"), calls,
                "the held travel's calls in game code; a new one needs the same probe as the mixin's");
        assertEquals(List.of(), wrong, "a held travel call whose line before is not `long x = FrameCost.start();` and whose line after is not"
                + " `FrameCost.end(FrameCost.HELD_TRAVEL_ON_CLIENT, x);`");
        assertTrue(FrameCost.HELD_TRAVEL_ON_CLIENT.contains("Holds.travel") && FrameCost.HELD_TRAVEL_ON_CLIENT.endsWith(" on the client")
                && !FrameCost.HELD_TRAVEL_ON_CLIENT.equals(TickCost.HELD_TRAVEL), "the row's name: " + FrameCost.HELD_TRAVEL_ON_CLIENT);
    }

    /**
     * Kit 3's drawing on vanilla's container screens is timed under its own row ({@code client/screen/VanillaKit.draw}), and a kit mixin
     * draws Kit's pieces only through that method or under that row itself, so no kit drawing goes untimed; no kit mixin extends a Screen class, so
     * {@link #everyScreenOfOursIsTimed} never reads one as a screen of ours ({@code VanillaScreensTest} checks that too).
     */
    @Test
    void theVanillaKitIsTimedUnderItsOwnRow() throws IOException {
        Map<Path, String> sources = sources();
        String kit = classSource(sources, "VanillaKit");
        Matcher draw = Pattern.compile("public static void draw\\(").matcher(kit);
        assertTrue(draw.find(), "VanillaKit has no draw method");
        String body = block(kit, kit.indexOf('{', draw.end()));
        assertTrue(timed(body), "VanillaKit.draw has no FrameCost probe");
        assertEquals(List.of(), namedElsewhere(body, "VanillaKit"), "VanillaKit.draw's probe ends under another row");
        assertTrue(body.contains("FrameCost.end(FrameCost.VANILLA_KIT,"), "VanillaKit.draw is timed under VANILLA_KIT");
        assertTrue(FrameCost.COVERED.contains(FrameCost.VANILLA_KIT), "VANILLA_KIT is a covered row");
        Set<String> kitMixins = new TreeSet<>();
        Set<String> drawingOutside = new TreeSet<>();
        Pattern drawsItself = Pattern.compile("\\bKit\\.(?:panel|slot|pane|thin|frame)\\(");
        sources.forEach((file, text) -> {
            String name = simpleName(file);
            if (name.endsWith("KitMixin")) {
                kitMixins.add(name);
                if (drawsItself.matcher(text).find() && !text.contains("FrameCost.end(FrameCost.VANILLA_KIT")) {
                    drawingOutside.add(name);
                }
            }
        });
        assertTrue(kitMixins.contains("ContainerScreenKitMixin"), "the scan found only " + kitMixins + ", so it has stopped working");
        assertEquals(Set.of(), drawingOutside, "kit mixins drawing Kit's pieces themselves without timing them under FrameCost.VANILLA_KIT");
    }

    @Test
    void everyNameAProbeUsesIsCoveredAndEveryCoveredNameIsUsed() throws IOException, ReflectiveOperationException {
        Set<String> used = new TreeSet<>();
        for (String text : sources().values()) {
            Matcher matcher = NAMED_END.matcher(text);
            while (matcher.find()) {
                used.add(matcher.group(1));
            }
        }
        Set<String> values = new HashSet<>();
        Set<String> notCovered = new TreeSet<>();
        for (String constant : used) {
            Field field = FrameCost.class.getField(constant);
            String value = (String) field.get(null);
            values.add(value);
            if (!FrameCost.COVERED.contains(value)) {
                notCovered.add(constant);
            }
        }
        assertEquals(Set.of(), notCovered, "names timed but missing from FrameCost.COVERED");
        Set<String> unused = new TreeSet<>(FrameCost.COVERED);
        unused.removeAll(values);
        assertEquals(Set.of(), unused, "names in FrameCost.COVERED that no probe uses");
        assertEquals(FrameCost.COVERED.size(), new HashSet<>(FrameCost.COVERED).size(), "every covered name once");
    }
}
