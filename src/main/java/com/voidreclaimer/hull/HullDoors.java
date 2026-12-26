package com.voidreclaimer.hull;

import com.voidreclaimer.api.event.DoorMovedEvent;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipEvents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Hull Doors and Hatches: steel that a hand opens, as wood does, and redstone too. What a script may do with them
 * ({@code compat/cc/DoorPeripheral}, the plan in {@code docs/design/ships-and-stations.md}): open and close them as a hand would, but
 * never against a redstone signal that holds them.
 */
public final class HullDoors {
    /** Steel that opens by hand: iron's sounds, and no wind charge or arrow pushes it. */
    public static final BlockSetType HULL = BlockSetType.register(new BlockSetType("void_reclaimer:hull", true, false, false,
            BlockSetType.PressurePlateSensitivity.EVERYTHING, SoundType.METAL, SoundEvents.IRON_DOOR_CLOSE, SoundEvents.IRON_DOOR_OPEN,
            SoundEvents.IRON_TRAPDOOR_CLOSE, SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));

    private HullDoors() {}

    /** Tells addons that the door made of {@code blocks} went {@code from} so far open {@code to} so far ({@link DoorMovedEvent}), once every block of it has changed. */
    public static void tellMoved(Level level, List<BlockPos> blocks, float from, float to) {
        if (from != to && !blocks.isEmpty() && level instanceof ServerLevel server) {
            ShipEvents.ask(new DoorMovedEvent(server, blocks, Ships.idAt(server, blocks.get(0)), from, to), "the door stays as it is");
        }
    }

    /** Whether {@code state} is one of ours. */
    public static boolean isHullDoor(BlockState state) {
        return state.getBlock() instanceof HullDoorBlock || state.getBlock() instanceof HullHatchBlock || MovingDoor.of(state) != null;
    }

    public static boolean isOpen(BlockState state) {
        return isHullDoor(state) && state.getValue(BlockStateProperties.OPEN);
    }

    /** Whether the door at {@code pos} is open: for a Sliding or Iris Hatch, whether its door is open at all, partway or more. */
    public static boolean isOpen(Level level, BlockPos pos) {
        MovingDoor door = MovingDoor.of(level.getBlockState(pos));
        return door != null ? door.target(level, pos) > 0f : isOpen(level.getBlockState(pos));
    }

    /** Whether a redstone signal holds it, open; nothing but the signal can close it then. */
    public static boolean isPowered(BlockState state) {
        return isHullDoor(state) && state.getValue(BlockStateProperties.POWERED);
    }

    /** Whether a redstone signal holds the door at {@code pos}: for a Sliding or Iris Hatch, a signal at any block of its door. */
    public static boolean isPowered(Level level, BlockPos pos) {
        MovingDoor door = MovingDoor.of(level.getBlockState(pos));
        return door != null ? door.powered(level, pos) : isPowered(level.getBlockState(pos));
    }

    /**
     * Opens or closes the door or hatch at {@code pos} as a hand would, with its sound. Does nothing while a redstone signal holds it, or
     * when it is already so. Returns whether it moved.
     */
    public static boolean setOpen(Level level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        MovingDoor moving = MovingDoor.of(state);
        if (moving != null) {
            return !moving.powered(level, pos) && moving.setOpenness(level, pos, open ? 1f : 0f, null);
        }
        if (!isHullDoor(state) || isPowered(state) || isOpen(state) == open) {
            return false;
        }
        if (state.getBlock() instanceof HullDoorBlock door) {
            door.setOpen(null, level, state, pos, open);
        } else if (state.getBlock() instanceof HullHatchBlock hatch) {
            hatch.setOpen(level, pos, state, open);
        }
        return true;
    }
}
