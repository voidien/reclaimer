package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.api.body.SizeClass;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Which bodies a module's {@code min_size} lets carry it (module-sizes), and what a refusal and the descriptions say. */
class ModuleSizeTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static int rank(net.minecraft.resources.ResourceKey<SizeClass> size) {
        return BuiltinBodies.SIZE_CLASSES.get(size).rank();
    }

    @Test
    void aModuleFitsItsSizeAndBigger() {
        SizeClass mech = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.MECH_SIZE);
        assertEquals(BodyRules.Check.TOO_SMALL, BodyRules.fitsSize(mech, rank(BuiltinBodies.DRONE_SIZE)));
        assertEquals(BodyRules.Check.TOO_SMALL, BodyRules.fitsSize(mech, rank(BuiltinBodies.DIVER_SIZE)), "the Mech's modules are not the Diver's (the owner, 2026-12-22)");
        assertEquals(BodyRules.Check.OK, BodyRules.fitsSize(mech, rank(BuiltinBodies.MECH_SIZE)));
        assertEquals(BodyRules.Check.OK, BodyRules.fitsSize(mech, rank(BuiltinBodies.COLOSSUS_SIZE)));
    }

    @Test
    void aSizeNothingLoadedHasFitsNobody() {
        for (SizeClass size : BuiltinBodies.SIZE_CLASSES.values()) {
            assertEquals(BodyRules.Check.UNKNOWN_SIZE, BodyRules.fitsSize(null, size.rank()), "rank " + size.rank());
        }
    }

    /** The owner's answer of 2026-12-22 (row n1222y-q-uplink-milestone): the Uplink Module opens with the Mech, the smallest body that carries it. */
    @Test
    void theUplinkModuleOpensWithTheMechThatCarriesIt() throws IOException {
        Path recipes = root().resolve("src/generated/resources/data/void_reclaimer/recipe/replicator");
        String module = JsonParser.parseString(Files.readString(recipes.resolve("uplink_module.json"))).getAsJsonObject().get("milestone").getAsString();
        assertEquals("void_reclaimer:expansion", module);
        assertEquals(JsonParser.parseString(Files.readString(recipes.resolve("mech_shell_parts.json"))).getAsJsonObject().get("milestone").getAsString(), module);
    }

    @Test
    void everyRefusalHasItsLineAndTheDescriptionsNameTheBody() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (BodyRules.Check check : BodyRules.Check.values()) {
            String key = BodyRules.messageKey(check);
            assertTrue(key == null || lang.has(key), "no line for " + check);
        }
        String about = "replicator.void_reclaimer.description.";
        assertTrue(lang.get(about + "uplink_module").getAsString().contains("a Mech or larger"));
        assertTrue(lang.get(about + "ion_drive").getAsString().contains("for a Colossus"));
        assertTrue(lang.get(about + "gyro_stabiliser").getAsString().contains("on a Colossus"));
    }
}
