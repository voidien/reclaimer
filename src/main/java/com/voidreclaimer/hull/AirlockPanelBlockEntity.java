package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlockEntities;
import dev.ryanhcode.sable.Sable;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * An Airlock Panel at work: it knows the ways out of its room ({@link AirlockRoom}), looks at them every {@link #EVERY} ticks and does what
 * {@link AirlockCycle} says. It looks for the room again at a press, when a door it knows is gone, and now and then, for a wall or a door that has changed. While a
 * door of its room isn't loaded it does nothing. Saved: which way was open last, and the one asked for, so a cycle cut off goes on.
 */
public class AirlockPanelBlockEntity extends BlockEntity {
    /** Ticks between two looks at the doors. */
    public static final int EVERY = 2;
    /** Ticks between two searches of the room. */
    public static final int SEARCH_EVERY = 100;
    /** The most ticks between two searches while it finds no closed room: each search that finds none doubles the wait up to this. */
    private static final int SEARCH_LEAST = 400;
    /** How near the panel a player is told why a door shut, in blocks. */
    private static final double TELLS = 8;
    private static final String LAST = "last_way";
    private static final String ASKED = "asked_way";

    private final AirlockCycle cycle = new AirlockCycle();
    private AirlockRoom.Found room = AirlockRoom.OPEN;
    private int untilSearch;
    private int searchWait = SEARCH_EVERY;
    private int savedLast = -1;
    private int savedAsked = -1;

    public AirlockPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIRLOCK_PANEL.get(), pos, state);
    }

    /** Asks for the next way out. What stopped it, or null: nothing did, or it is on its way already. */
    @Nullable
    public Component press() {
        if (cycle.cycling()) {
            return null;
        }
        search();
        if (!room.closed()) {
            return Component.translatable("message.void_reclaimer.airlock_panel.not_closed", AirlockRoom.MOST);
        }
        if (!room.isAirlock()) {
            return Component.translatable("message.void_reclaimer.airlock_panel.few_doors", room.ways().size());
        }
        return cycle.next(seen(true)) || cycle.cycling() ? null : Component.translatable("message.void_reclaimer.airlock_panel.held");
    }

    /** Asks for the next way out, as a hand does. False if it can't: no airlock, cycling, or held by redstone. */
    public boolean next() {
        return ready() && cycle.next(seen(true));
    }

    /** Asks for the way {@code way}, counted from 0. False if it can't: no such way, open already, cycling, or held by redstone. */
    public boolean open(int way) {
        return ready() && cycle.ask(seen(true), way);
    }

    private boolean ready() {
        if (cycle.cycling()) {
            return false;
        }
        search();
        return room.isAirlock();
    }

    /** How many ways out its room has, 0 if it is no airlock. */
    public int ways() {
        return room.isAirlock() ? room.ways().size() : 0;
    }

    /** The way that stands open, counted from 0, or -1. */
    public int openWay() {
        List<AirlockCycle.Way> ways = room.isAirlock() ? seen(false) : List.of();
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
        if (!doorsLoaded()) {
            return;
        }
        untilSearch -= EVERY;
        if (untilSearch <= 0 && !cycle.cycling() || !doorsStand()) {
            search();
        }
        if (!room.isAirlock()) {
            show(AirlockCycle.Look.OFF);
            return;
        }
        AirlockCycle.Step step = cycle.step(seen(false), EVERY);
        for (int way : step.shut()) {
            if (set(way, false) && step.look() == AirlockCycle.Look.HELD) {
                tellHeld();
            }
        }
        if (step.open() >= 0) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.25f, 0.7f);
            set(step.open(), true);
        }
        if (cycle.last() != savedLast || cycle.asked() != savedAsked) {
            savedLast = cycle.last();
            savedAsked = cycle.asked();
            setChanged();
        }
        show(step.look());
    }

    /** Finds the room again. The cycle goes on if its ways are the same, or if it was cut off with that many. */
    private void search() {
        AirlockRoom.Found found = level == null ? AirlockRoom.OPEN : AirlockRoom.around(level, worldPosition);
        searchWait = found.closed() ? SEARCH_EVERY : Math.min(SEARCH_LEAST, searchWait * 2);
        untilSearch = searchWait;
        if (!found.loaded() && room.isAirlock()) {
            return;
        }
        List<List<BlockPos>> before = room.ways();
        room = found;
        if (room.isAirlock() && !room.ways().equals(before)) {
            cycle.resume(savedLast < room.ways().size() ? savedLast : -1, before.isEmpty() && savedAsked < room.ways().size() ? savedAsked : -1);
        } else if (!room.isAirlock()) {
            cycle.restart(savedLast);
            // A room that opened up ends its cycle for good; one not loaded yet may still go on with it.
            savedAsked = found.loaded() ? -1 : savedAsked;
            setChanged();
        }
    }

    private boolean doorsLoaded() {
        for (List<BlockPos> way : room.ways()) {
            for (BlockPos door : way) {
                if (!level.isLoaded(door)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Says to whoever is near why a door shut in their face. */
    private void tellHeld() {
        if (level instanceof ServerLevel server) {
            Vec3 here = Sable.HELPER.projectOutOfSubLevel(server, worldPosition.getCenter());
            for (ServerPlayer player : server.players()) {
                if (player.position().closerThan(here, TELLS)) {
                    player.displayClientMessage(Component.translatable("message.void_reclaimer.airlock_panel.shut_held"), true);
                }
            }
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

    /** The ways as they are now; whether redstone holds a shut one is looked at only {@code withShut}, as a press needs. */
    private List<AirlockCycle.Way> seen(boolean withShut) {
        return room.ways().stream().map(way -> {
            boolean open = false;
            boolean still = true;
            boolean held = false;
            for (BlockPos door : way) {
                MovingDoor moving = MovingDoor.of(level.getBlockState(door));
                boolean opened = HullDoors.isOpen(level, door);
                open |= opened;
                still &= moving == null || !moving.isMoving(level, door);
                held |= (opened || withShut) && HullDoors.isPowered(level, door);
            }
            return new AirlockCycle.Way(open, still, held);
        }).toList();
    }

    private boolean set(int way, boolean open) {
        boolean moved = false;
        for (BlockPos door : room.ways().get(way)) {
            moved |= HullDoors.setOpen(level, door, open);
        }
        return moved;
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
        tag.putInt(ASKED, savedAsked);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        savedLast = tag.contains(LAST) ? tag.getInt(LAST) : -1;
        savedAsked = tag.contains(ASKED) ? tag.getInt(ASKED) : -1;
    }
}
