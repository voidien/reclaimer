package com.voidreclaimer.api.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A design's heavy parts (heavy-parts-in-wrecks): none without the field, so every older design loads as it was; read in order; and a block
 * no mod registers costs that entry alone, not the whole design (extensibility rule 9).
 */
class RelicHeavyPartsCodecTest {
    private static final String DESIGN = """
            {"kind": "void_reclaimer:ship", "loot": "minecraft:chests/simple_dungeon",
             "shape": {"built": "void_reclaimer:ship_hull", "max_length": 12}%s}""";

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static RelicDesign read(String parts) {
        String json = DESIGN.formatted(parts == null ? "" : ", \"heavy_parts\": " + parts);
        return RelicDesign.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static List<BlockState> defaults(net.minecraft.world.level.block.Block... blocks) {
        return java.util.Arrays.stream(blocks).map(net.minecraft.world.level.block.Block::defaultBlockState).toList();
    }

    @Test
    void aDesignWithoutHeavyPartsHasNone() {
        assertTrue(read(null).heavyParts().isEmpty());
    }

    @Test
    void heavyPartsAreReadInOrder() {
        assertEquals(defaults(Blocks.ANVIL, Blocks.FURNACE, Blocks.ANVIL),
                read("[{\"Name\": \"minecraft:anvil\"}, {\"Name\": \"minecraft:furnace\"}, {\"Name\": \"minecraft:anvil\"}]").heavyParts());
    }

    @Test
    void aBlockNoModRegistersCostsThatPartAlone() {
        RelicDesign design = read("[{\"Name\": \"somepack:engine\"}, {\"Name\": \"minecraft:furnace\"}]");
        assertEquals(defaults(Blocks.FURNACE), design.heavyParts());
        assertEquals(12, design.shape().maxLength(), "the rest of the design was not read");
    }
}
