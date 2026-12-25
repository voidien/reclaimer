package com.voidreclaimer.machine;

import com.voidreclaimer.Config;
import com.voidreclaimer.hull.DoorGroups;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.PlotRoom;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * A Folded Solar Wing: a {@link SolarPanelBlockEntity} whose sheet is {@link SolarWingRules#LENGTH} blocks away from it. All the way out, it makes
 * what a Solar Panel in each of those blocks would, by the same rule, light and config, and holds as much; folded or on its way it makes nothing. It
 * shares, pushes and is read as a panel is. Once a second it looks whether its sheets are all there, and folds if one is not.
 */
public class SolarWingBlockEntity extends SolarPanelBlockEntity {
    private static final String MOVED_AT = "moved_at";
    private static final String FROM = "from";
    /** The game time it last set off, and how far out it was then. */
    private long movedAt = Long.MIN_VALUE / 2;
    private float from;
    /** What its sheets make together a tick, once it is out. */
    private int making;

    public SolarWingBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOLAR_WING.get(), pos, state);
    }

    public boolean isOpen() {
        return getBlockState().getValue(SolarWingBlock.OPEN);
    }

    /** How far out it is at game tick {@code tick} plus {@code partial}, 0 folded to 1 all the way. */
    public float opennessAt(long tick, float partial) {
        return DoorGroups.between(from, isOpen() ? 1f : 0f, (float) (tick - movedAt) + partial, SolarWingRules.TICKS);
    }

    public boolean isOut() {
        return level != null && isOpen() && opennessAt(level.getGameTime(), 0f) >= 1f;
    }

    @Override
    public int energyCapacity() {
        return Config.SOLAR_PANEL_BUFFER.get() * SolarWingRules.LENGTH;
    }

    @Override
    public int generation() {
        return isOut() && Config.isEnabled("solarPanel") ? making : 0;
    }

    @Override
    public void refresh() {
        super.refresh();
        making = 0;
        if (!(level instanceof ServerLevel server) || !isOpen()) {
            return;
        }
        Direction way = getBlockState().getValue(SolarWingBlock.FACING);
        int brightest = 0;
        for (int out = 1; out <= SolarWingRules.LENGTH; out++) {
            BlockPos at = worldPosition.relative(way, out);
            if (!server.isLoaded(at)) {
                continue;
            }
            if (server.getBlockState(at) != ModBlocks.SOLAR_WING_SHEET.get().sheet(way, out)) {
                set(false);
                return;
            }
            int light = Sunlight.at(server, at);
            brightest = Math.max(brightest, light);
            making += SolarPanelRules.gain(light, Config.SOLAR_PANEL_FE_PER_TICK.get(), facing());
        }
        lit(brightest);
    }

    /** What stands in its way when it would unfold, or null: a block's name and how far out it is. */
    @Nullable
    public Blocked blocked() {
        Direction way = getBlockState().getValue(SolarWingBlock.FACING);
        for (int out = 1; level != null && out <= SolarWingRules.LENGTH; out++) {
            BlockPos at = worldPosition.relative(way, out);
            BlockState sheet = ModBlocks.SOLAR_WING_SHEET.get().sheet(way, out);
            if (!PlotRoom.isOpen(level, at) || !level.isInWorldBounds(at)) {
                return new Blocked(Component.translatable("message.void_reclaimer.solar_wing.edge"), out);
            }
            BlockState there = level.getBlockState(at);
            if (there != sheet && !there.canBeReplaced()) {
                return new Blocked(there.getBlock().getName(), out);
            }
            if (!level.isUnobstructed(sheet, at, CollisionContext.empty()) || Ships.hullOverhead(level, at.getBottomCenter()) && !Ships.inPlots(level, at)) {
                return new Blocked(Component.translatable("message.void_reclaimer.solar_wing.body"), out);
            }
        }
        return null;
    }

    public record Blocked(Component what, int out) {}

    /** Unfolds or folds this wing and those beside it, and says what came of it. A wing with something in its way stays folded; the others go. */
    public Component move(boolean open) {
        int moved = 0;
        Blocked first = null;
        for (BlockPos at : SolarWingBlock.row(level, worldPosition)) {
            if (level.getBlockEntity(at) instanceof SolarWingBlockEntity wing) {
                Blocked blocked = wing.set(open);
                moved += blocked == null ? 1 : 0;
                first = first == null ? blocked : first;
            }
        }
        MutableComponent said = first != null
                ? Component.translatable("message.void_reclaimer.solar_wing.blocked", SolarWingRules.LENGTH, first.what(), first.out())
                : Component.translatable("message.void_reclaimer.solar_wing." + (open ? "opens" : "folds"));
        return said.withStyle(first != null ? ChatFormatting.RED : ChatFormatting.GRAY);
    }

    /** Unfolds or folds this wing alone; what is in its way, if it could not. */
    @Nullable
    public Blocked set(boolean open) {
        if (level == null || level.isClientSide() || open == isOpen()) {
            return null;
        }
        Blocked blocked = open ? blocked() : null;
        if (blocked != null) {
            return blocked;
        }
        long now = level.getGameTime();
        from = opennessAt(now, 0f);
        movedAt = now;
        making = 0;
        Direction way = getBlockState().getValue(SolarWingBlock.FACING);
        level.setBlock(worldPosition, getBlockState().setValue(SolarWingBlock.OPEN, open), Block.UPDATE_ALL);
        if (open) {
            // From the root out: aboard a ship each makes room for the next (PlotRoom).
            for (int out = 1; out <= SolarWingRules.LENGTH; out++) {
                level.setBlock(worldPosition.relative(way, out), ModBlocks.SOLAR_WING_SHEET.get().sheet(way, out), Block.UPDATE_ALL);
            }
        } else {
            SolarWingBlock.clearSheets(level, worldPosition, way);
        }
        level.playSound(null, worldPosition, open ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.4f, 0.7f);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return null;
    }

    @Override
    public List<Component> goggleLines() {
        List<Component> lines = new java.util.ArrayList<>(super.goggleLines());
        lines.set(0, getBlockState().getBlock().getName());
        if (!isOpen()) {
            // Folded, the light where its root stands says nothing about what it would make.
            return new java.util.ArrayList<>(List.of(lines.get(0), Component.translatable("goggles.void_reclaimer.solar_wing.folded").withStyle(ChatFormatting.GRAY), lines.get(lines.size() - 1)));
        }
        return lines;
    }

    /** As far as it may reach, for its renderer's bounding box. */
    public AABB renderBox() {
        Direction way = getBlockState().getValue(SolarWingBlock.FACING);
        return new AABB(worldPosition).expandTowards(net.minecraft.world.phys.Vec3.atLowerCornerOf(way.getNormal()).scale(SolarWingRules.LENGTH));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("making", making);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        making = tag.getInt("making");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong(MOVED_AT, movedAt);
        tag.putFloat(FROM, from);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        movedAt = tag.contains(MOVED_AT) ? tag.getLong(MOVED_AT) : Long.MIN_VALUE / 2;
        from = DoorGroups.openness(tag.getFloat(FROM));
    }
}
