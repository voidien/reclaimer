package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The rotor's model ({@code models/block/machine_rotor.json}). Flywheel bakes {@link MachineRotorVisual}'s mesh by the render type the model
 * names, solid when it names none, and the axis texture is mostly see-through: drawn solid, those texels came out black (seen in the test
 * client, 2026-12-01). The renderer always drew it cut out, whatever the model said.
 */
class MachineRotorModelTest {
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void theRotorIsCutOutSoFlywheelDrawsItsSeeThroughTexelsAsNothing() throws IOException {
        Path model = root().resolve("src/main/resources/assets/void_reclaimer/models/block/machine_rotor.json");
        JsonObject json = JsonParser.parseString(Files.readString(model)).getAsJsonObject();
        assertEquals("minecraft:cutout", json.has("render_type") ? json.get("render_type").getAsString() : "none (solid)",
                "the rotor model's render type, which Flywheel bakes its visual by");
    }
}
