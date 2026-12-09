package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Which of our module and tool items have no body model. A fitted part is drawn from {@code geo/module/<item id>.geo.json}
 * ({@code BodyPartsLayer.drawPart}, through GeckoLib's cache), and a part with no such file draws nothing at all, so a new module
 * without art would sit unseen on the body. The owner asked for this check rather than for the art (2026-11-30, n1201a-i-state): every
 * module item with no model has to be on {@link #NO_MODEL_YET}, a list that shrinks as models arrive (the test fails when one on it
 * gets a model, so the list never goes stale).
 *
 * <p>The plain stand-in shape for a module with no model (n1201a-p-prices-art) does not count as a model here: it keeps a fitted part
 * from vanishing, but the part still needs its art, so it stays on this list until its own {@code .geo.json} arrives. The items are read
 * from {@code ModItems} as {@code tools/art/asset_list.py} reads it, every {@code DeferredItem<ModuleItem>} (the {@code module(...)} and
 * {@code tool(...)} helpers and the Running Lights), because the registry needs the game to start and this runs in fastTest.
 */
class ModuleModelsListedTest {
    private static final Path ROOT = root();
    private static final String ITEMS = "src/main/java/com/voidreclaimer/registry/ModItems.java";
    private static final String MODELS = "src/main/resources/assets/void_reclaimer/geo/module";
    private static final Pattern MODULE_ITEM = Pattern.compile("DeferredItem<ModuleItem>\\s+\\w+\\s*=\\s*[\\w.]+\\(\\s*\"([a-z0-9_]+)\"");

    /** The module and tool items that have no body model yet, so draw nothing when fitted (36 on 2026-12-01). */
    static final Set<String> NO_MODEL_YET = Set.of(
            // Sensors.
            "storm_scanner", "signal_mapper", "range_module", "wreck_finder", "ore_prospector", "relic_scanner", "gravimeter", "minds_eye",
            "swarm_uplink",
            // Tools.
            "repair_arm", "mining_laser", "tractor_beam", "cutting_torch", "cloud_collector", "heavy_salvage_tool",
            // Cores and engines.
            "core_mk3", "core_mk4", "ion_drive", "rcs_jets", "runaway_thruster", "afterburner",
            // Storage and cargo.
            "ark_cell", "cargo_hold", "seed_vault", "dust_compressor_mk1", "dust_compressor_mk2", "dust_compressor_mk3",
            // Hull and utility.
            "hull_plating_mk1", "hull_plating_mk2", "hull_plating_mk3", "uplink_module", "mag_boots", "landing_module", "deflector",
            "toxic_air_filter", "compact_gyro", "gyro_stabiliser", "ion_shielding");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The ids of the module items registered in {@code source} (the text of {@code ModItems}). */
    static Set<String> moduleItems(String source) {
        Set<String> ids = new TreeSet<>();
        Matcher matcher = MODULE_ITEM.matcher(source);
        while (matcher.find()) {
            ids.add(matcher.group(1));
        }
        return ids;
    }

    /** The module ids that have a body model, from the file names under {@code geo/module}. */
    private static Set<String> modelled() throws IOException {
        Set<String> ids = new TreeSet<>();
        try (var files = Files.list(ROOT.resolve(MODELS))) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".geo.json"))
                    .forEach(n -> ids.add(n.substring(0, n.length() - ".geo.json".length())));
        }
        return ids;
    }

    @Test
    void everyModuleWithNoModelIsOnTheList() throws IOException {
        Set<String> items = moduleItems(Files.readString(ROOT.resolve(ITEMS)));
        assertTrue(items.size() > 40, "found only " + items.size() + " module items in " + ITEMS + ": has the way they are registered changed?");
        Set<String> models = modelled();
        Set<String> without = new TreeSet<>(items);
        without.removeAll(models);
        Set<String> unlisted = new TreeSet<>(without);
        unlisted.removeAll(NO_MODEL_YET);
        assertEquals(Set.of(), unlisted, "these module items have no model in " + MODELS + ", so they draw nothing on the body: add a "
                + "model (the art skill), or name them in ModuleModelsListedTest.NO_MODEL_YET to say the art is still to come");
        Set<String> stale = new TreeSet<>(NO_MODEL_YET);
        stale.removeAll(without);
        assertEquals(Set.of(), stale, "these are on ModuleModelsListedTest.NO_MODEL_YET but have a model now, or are no longer module items: "
                + "take them off the list");
    }

    @Test
    void theReaderFindsEveryWayAModuleIsRegistered() {
        String source = String.join("\n", List.of(
                "public static final DeferredItem<ModuleItem> A = module(\"a\", ModuleStats.simple(ModuleKind.SENSOR, 1, 0.2f));",
                "public static final DeferredItem<ModuleItem> B = tool(\"b\", stats, \"drill\");",
                "public static final DeferredItem<ModuleItem> C = ITEMS.register(\"c\", () -> new RunningLightsItem(props));",
                "public static final DeferredItem<SectionItem> D = section(\"d\", socket, 1, s -> s);"));
        assertEquals(Set.of("a", "b", "c"), moduleItems(source));
    }
}
