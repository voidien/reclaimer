package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.ar.ArShape;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * What a ghost block or ghost item of the AR draws (docs/design/ui.md, "HUD Link Mk II and AR"; the {@code ar-ghosts} PR): a ghost
 * block's block state, its block's default state with each property the shape names set when the block has that property and the value is
 * one of its values, and a ghost item's stack of one. An id this game does not know, air, or an item with no model of its own draws nothing
 * and the shape is kept as the server sent it (CLAUDE.md, Extensibility 9: never crash, never drop); a property the block lacks, or a value
 * it cannot take, is left at the default. Each answer is kept, so a frame looks nothing up again: block states and items are shared and
 * never change (FerriteCore), and the kept answers are forgotten past {@link #MOST} of them. Render thread only.
 */
public final class ArGhosts {
    /** The most answers kept of each kind before they are all forgotten: twice the most shapes a scene can hold at the config's ceiling. */
    static final int MOST = 4096;

    private static final Map<ArShape.Block, Optional<BlockState>> STATES = new HashMap<>();
    private static final Map<ArShape.Item, Optional<ItemStack>> STACKS = new HashMap<>();

    private ArGhosts() {}

    /** {@code block}'s state, or null for one that draws nothing: an unknown id, or air. */
    @Nullable
    public static BlockState state(ArShape.Block block) {
        if (STATES.size() >= MOST) {
            STATES.clear();
        }
        return STATES.computeIfAbsent(block, ArGhosts::resolve).orElse(null);
    }

    /** {@code item}'s stack of one, or null for one that draws nothing: an unknown id, or air. The stack is shared: never change it. */
    @Nullable
    public static ItemStack stack(ArShape.Item item) {
        if (STACKS.size() >= MOST) {
            STACKS.clear();
        }
        return STACKS.computeIfAbsent(item, key -> BuiltInRegistries.ITEM.getOptional(key.id())
                .filter(found -> found != Items.AIR).map(ArGhosts::one)).orElse(null);
    }

    /**
     * Whether a shape of {@code form} is drawn each frame and kept in no instance buffer: text, a ghost block, a ghost item, or a program's
     * mesh (not a unit mesh: {@link ArMeshes#program}).
     */
    public static boolean perFrame(ArShape.Form form) {
        return form instanceof ArShape.Text || form instanceof ArShape.Block || form instanceof ArShape.Item || form instanceof ArShape.Mesh
                || form instanceof ArShape.Feed;
    }

    /** How many answers are kept: for a test. */
    static int kept() {
        return STATES.size() + STACKS.size();
    }

    /** Forgets every kept answer. */
    public static void clear() {
        STATES.clear();
        STACKS.clear();
    }

    private static ItemStack one(Item item) {
        return new ItemStack(item);
    }

    private static Optional<BlockState> resolve(ArShape.Block block) {
        Optional<Block> found = BuiltInRegistries.BLOCK.getOptional(block.id());
        if (found.isEmpty()) {
            return Optional.empty();
        }
        BlockState state = found.get().defaultBlockState();
        if (state.isAir()) {
            return Optional.empty();
        }
        for (Map.Entry<String, String> named : block.state().entrySet()) {
            Property<?> property = found.get().getStateDefinition().getProperty(named.getKey());
            if (property != null) {
                state = with(state, property, named.getValue());
            }
        }
        return Optional.of(state);
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(parsed -> state.setValue(property, parsed)).orElse(state);
    }
}
