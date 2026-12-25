package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An Airlock Panel at work: it knows the ways out of its room ({@link AirlockRoom}), looks at them every {@link #EVERY} ticks and does what
 * {@link AirlockCycle} says. It looks for the room again at a press, when a door it knows is gone, and now and then while it knows none.
 * Saved: only which way was open last, so a press after a load goes on to the other.
 */
public class AirlockPanelBlockEntity extends BlockEntity {
    /** Ticks between two looks at the doors. */
    public static final int EVERY = 2;
    /** Ticks between two searches for a room while there is none. */
    private static final int SEARCH_EVERY = 100;
    private static final String LAST = "last_way";

    private final AirlockCycle cycle = new AirlockCycle();
    private AirlockRoom.Found room = new AirlockRoom.Found(false, List.of());
    private int untilSearch;
    private int savedLast = -1;

    public AirlockPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIRLOCK_PANEL.get(), pos, state);
    }

    /** Asks for the next way out. What stopped it, or null. */
    @Nullable
    public Component press() {
        search();
        if (!room.closed()) {
            return Component.translatable("message.void_reclaimer.airlock_panel.not_closed");
        }
        if (!room.isAirlock()) {
            return Component.translatable("message.void_reclaimer.airlock_panel.few_doors", room.ways().size());
        }
        List<AirlockCycle.Way> ways = seen();
        if (ways.stream().anyMatch(AirlockCycle.Way::held)) {
            return Component.translatable("message.void_reclaimer.airlock_panel.held");
        }
        cycle.next(ways);
        return null;
    }

    /** Asks for the next way out, as a hand does. False if it can't: no airlock, cycling, or held by redstone. */
    public boolean next() {
        search();
        return room.isAirlock() && cycle.next(seen());
    }

    /** Asks for the way {@code way}, counted from 0. False if it can't: no such way, open already, cycling, or held by redstone. */
    public boolean open(int way) {
        search();
        return room.isAirlock() && cycle.ask(seen(), way);
    }

    /** How many ways out its room has, 0 if it is no airlock. */
    public int ways() {
        return room.isAirlock() ? room.ways().size() : 0;
    }

    /** The way that stands open, counted from 0, or -1. */
    public int openWay() {
        List<AirlockCycle.Way> ways = room.isAirlock() ? seen() : List.of();
        for (int i = 0; i < ways.size(); i++) {
            if (ways.get(i).open()) {
                return i;
            }
        }
        return -1;
    }

    public AirlockCycle.Look look() {
        return getBlockState().getValue(AirlockPanelBlock.LOOK);
    }

    void tick() {
        if (level == null || (level.getGameTime() + worldPosition.asLong()) % EVERY != 0) {
            return;
        }
        if (!room.isAirlock() || !doorsStand()) {
            untilSearch -= EVERY;
            if (room.isAirlock() || untilSearch <= 0) {
                search();
            }
        }
        if (!room.isAirlock()) {
            show(AirlockCycle.Look.OFF);
            return;
        }
        AirlockCycle.Step step = cycle.step(seen(), EVERY);
        for (int way : step.shut()) {
            set(way, false);
        }
        if (step.open() >= 0) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.25f, 0.7f);
            set(step.open(), true);
        }
        if (cycle.last() != savedLast) {
            savedLast = cycle.last();
            setChanged();
        }
        show(step.look());
    }

    /** Finds the room again. The cycle goes on if its ways are the same. */
    private void search() {
        untilSearch = SEARCH_EVERY;
        List<List<BlockPos>> before = room.ways();
        room = level == null ? new AirlockRoom.Found(false, List.of()) : AirlockRoom.around(level, worldPosition);
        if (!room.ways().equals(before)) {
            cycle.restart(savedLast < room.ways().size() ? savedLast : -1);
        }
    }

    private boolean doorsStand() {
        for (List<BlockPos> way : room.ways()) {
            for (BlockPos door : way) {
                if (!HullDoors.isHullDoor(level.getBlockState(door))) {
                    return false;
                }
            }
        }
        return true;
    }

    private List<AirlockCycle.Way> seen() {
        return room.ways().stream().map(way -> {
            boolean open = false;
            boolean still = true;
            boolean held = false;
            for (BlockPos door : way) {
                MovingDoor moving = MovingDoor.of(level.getBlockState(door));
                boolean opened = HullDoors.isOpen(level, door);
                open |= opened;
                still &= moving == null || !moving.isMoving(level, door);
                held |= opened && HullDoors.isPowered(level, door);
            }
            return new AirlockCycle.Way(open, still, held);
        }).toList();
    }

    private void set(int way, boolean open) {
        for (BlockPos door : room.ways().get(way)) {
            HullDoors.setOpen(level, door, open);
        }
    }

    private void show(AirlockCycle.Look look) {
        BlockState state = getBlockState();
        if (state.getValue(AirlockPanelBlock.LOOK) != look) {
            level.setBlock(worldPosition, state.setValue(AirlockPanelBlock.LOOK, look), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(LAST, savedLast);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        savedLast = tag.contains(LAST) ? tag.getInt(LAST) : -1;
    }
}
