package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.ar.ArShape;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What a ghost block or item draws ({@link ArGhosts}): its state or stack, or nothing for an id this game does not know. Boots the game's
 * registries, so it runs in {@code test}, not {@code fastTest}.
 */
class ArGhostsTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void forget() {
        ArGhosts.clear();
    }

    private static ArShape.Block block(String id, Map<String, String> state) {
        return new ArShape.Block(0, 0, 0, ResourceLocation.parse(id), state);
    }

    @Test
    void aBlockWithNoStateIsItsDefault() {
        assertSame(Blocks.STONE.defaultBlockState(), ArGhosts.state(block("minecraft:stone", Map.of())));
    }

    @Test
    void namedPropertiesAreSet() {
        var state = ArGhosts.state(block("minecraft:oak_stairs", Map.of("facing", "east", "half", "top")));
        assertNotNull(state);
        assertEquals(Direction.EAST, state.getValue(StairBlock.FACING));
        assertEquals(Half.TOP, state.getValue(StairBlock.HALF));
    }

    @Test
    void aPropertyTheBlockLacksOrABadValueKeepsTheDefault() {
        var state = ArGhosts.state(block("minecraft:oak_stairs", Map.of("facing", "up", "lit", "true", "half", "top")));
        assertNotNull(state);
        assertEquals(Blocks.OAK_STAIRS.defaultBlockState().getValue(StairBlock.FACING), state.getValue(StairBlock.FACING));
        assertEquals(Half.TOP, state.getValue(StairBlock.HALF));
    }

    @Test
    void anUnknownIdOrAirDrawsNothing() {
        assertNull(ArGhosts.state(block("some_gone_mod:thing", Map.of())));
        assertNull(ArGhosts.state(block("minecraft:air", Map.of())));
        assertNull(ArGhosts.stack(new ArShape.Item(0, 0, 0, ResourceLocation.parse("some_gone_mod:thing"), 0.5)));
        assertNull(ArGhosts.stack(new ArShape.Item(0, 0, 0, ResourceLocation.parse("minecraft:air"), 0.5)));
    }

    @Test
    void anItemIsAStackOfOne() {
        var stack = ArGhosts.stack(new ArShape.Item(0, 0, 0, ResourceLocation.parse("minecraft:diamond"), 0.5));
        assertNotNull(stack);
        assertTrue(stack.is(Items.DIAMOND));
        assertEquals(1, stack.getCount());
    }

    @Test
    void answersAreKeptAndForgottenPastTheMost() {
        ArShape.Block stone = block("minecraft:stone", Map.of());
        ArGhosts.state(stone);
        ArGhosts.state(stone);
        assertEquals(1, ArGhosts.kept());
        for (int i = 0; i < ArGhosts.MOST + 1; i++) {
            ArGhosts.state(new ArShape.Block(i, 0, 0, ResourceLocation.parse("minecraft:stone"), Map.of()));
        }
        assertTrue(ArGhosts.kept() <= ArGhosts.MOST);
    }
}
