package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * handler of a frame or tick event, each block entity and entity renderer registered, the body's layers, the skies and every HUD layer.
 * It reads the source, so a new one added without a probe fails here, and every name a probe uses is in {@link FrameCost#COVERED}.
 */
class FrameCostCoveredTest {
    private static final Path ROOT = root();
    private static final Path MAIN = ROOT.resolve("src/main/java");
    private static final Path CLIENT = MAIN.resolve("com/voidreclaimer/VoidReclaimerClient.java");
    /** A probe's end, with the name it is counted under: {@code FrameCost.end(FrameCost.NAME, started)}. */
    private static final Pattern NAMED_END = Pattern.compile("FrameCost\\.end\\((?:com\\.voidreclaimer\\.debug\\.)?FrameCost\\.(\\w+),");

    /** The events fired once a frame (or once for each layer, entity or tooltip drawn in it) or once a client tick. */
    private static final Pattern PER_FRAME_EVENT = Pattern.compile("(?:[\\w.]*\\.)?(RenderLevelStageEvent|RenderFrameEvent\\.\\w+|RenderGuiEvent\\.\\w+"
            + "|RenderGuiLayerEvent\\.\\w+|ViewportEvent\\.\\w+|ComputeFovModifierEvent|CalculateDetachedCameraDistanceEvent|CalculatePlayerTurnEvent"
            + "|RenderHandEvent|RenderArmEvent|RenderPlayerEvent\\.\\w+|RenderLivingEvent\\.\\w+|RenderNameTagEvent|RenderHighlightEvent\\.\\w+"
            + "|RenderItemInFrameEvent|CustomizeGuiOverlayEvent\\.\\w+|ScreenEvent\\.Render\\.\\w+|ScreenEvent\\.BackgroundRendered"
            + "|ContainerScreenEvent\\.Render\\.\\w+|ClientTickEvent\\.\\w+|MovementInputUpdateEvent|RenderTooltipEvent\\.\\w+)\\b.*");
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
        assertTrue(found.size() > 70, "the scan found only " + found + ", so it has stopped working");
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
