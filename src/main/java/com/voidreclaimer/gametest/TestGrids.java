package com.voidreclaimer.gametest;

import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Quaterniond;

/**
 * The Control Panel's test grid in one call: a deck seven blocks square, assembled as a Sable ship, with a powered Gravity Generator in
 * its middle (its field holds a body on it), a chest, a Relay and a Jukebox on its top, and a strip of wired hull plates with a wired
 * conduit and a Hull Lamp along its south edge: carriers {@code #void_reclaimer:control_panel_hidden} hides. The GameTest pack hides the
 * Jukebox too (the tag's extension-point test). Built in deep space at {@code pos}, which it clears around; {@link Grid#remove} takes the
 * ship away and the Relay's row off the level's list.
 */
public final class TestGrids {
    /** The deck's half-width: seven blocks square. */
    public static final int HALF = 3;
    /** The Gravity Generator's field radius. */
    public static final int FIELD = 8;

    private TestGrids() {}

    /** The grid built: its deck (the ship, and the middle of its top in the ship's coordinates). */
    public record Grid(HeldDecks.Deck deck) {
        /** Removes the deck, and its Relay's row from the level's list (a lit relay's row would outlive the test, the gametest skill). */
        public void remove(ServerLevel level) {
            if (!deck.ship().isRemoved()) {
                for (BlockEntity entity : Ships.entitiesOf(level, deck.ship())) {
                    if (entity instanceof RelayBlockEntity relay) {
                        level.setData(ModAttachments.RELAYS, Relays.of(level).without(relay.id()));
                    }
                }
                deck.remove(level);
            }
        }
    }

    /** Builds the grid at {@code pos}, unturned. The chunks around it must be loaded (an {@code inEntityTickingArea} body). */
    public static Grid build(ServerLevel level, BlockPos pos) {
        return build(level, pos, (space, top) -> {});
    }

    /**
     * As {@link #build(ServerLevel, BlockPos)}, with {@code more} set on the deck before it is assembled (the level and the middle of the
     * deck's top, as {@link HeldDecks#build}'s {@code extra}); the deck's own blocks are set first.
     */
    public static Grid build(ServerLevel level, BlockPos pos, BiConsumer<ServerLevel, BlockPos> more) {
        return new Grid(HeldDecks.build(level, pos, HALF, new Quaterniond(), (space, top) -> {
            HeldDecks.generatorOn(space, top.below(), BlockPos.ZERO, FIELD);
            space.setBlock(top.offset(-2, 0, -2), Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(top.offset(-2, 0, -2), Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(top.offset(2, 0, -2), ModBlocks.RELAY.get().defaultBlockState(), 3);
            space.setBlock(top.offset(-2, 0, 0), Blocks.JUKEBOX.defaultBlockState(), 3);
            for (int x = -HALF; x <= HALF; x++) {
                space.setBlock(top.offset(x, -1, HALF), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            }
            space.setBlock(top.offset(0, 0, HALF), ModBlocks.WIRED_CONDUIT.get().defaultBlockState(), 3);
            space.setBlock(top.offset(2, 0, HALF), ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            more.accept(space, top);
        }));
    }
}
