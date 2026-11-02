package com.voidreclaimer.railgun;

import com.voidreclaimer.Config;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** The firing end of a railgun: load its crate with funnels or pipes, and give it a Catcher with a Sensor Card. */
public class CargoRailgunBlockEntity extends RailgunEnd {
    private static final String TARGET = "target";

    private final IItemHandler items = new InvWrapper(crate());
    @Nullable
    private SensorLink target;

    public CargoRailgunBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARGO_RAILGUN.get(), pos, state);
    }

    @Override
    public IItemHandler items() {
        return items;
    }

    /** The Catcher it fires at, or null. */
    @Nullable
    public SensorLink target() {
        return target;
    }

    public void setTarget(@Nullable SensorLink target) {
        this.target = target;
        setChanged();
    }

    /** How far it reaches now, in blocks: just under what a relay does at this Dyson tier, as far as a Helper Drone can be reached by signal. */
    public double range() {
        return level == null || level.getServer() == null ? 0.0 : Signal.relayRange(level.getServer()) * Config.RAILGUN_RANGE_SHARE.get();
    }

    /** How far off {@code link}'s Catcher was when the card last read it, or -1 with no way to tell: this end in a ship that has gone. */
    public double distanceTo(SensorLink link) {
        Vec3 place = level instanceof ServerLevel server ? Ships.worldCentre(server, worldPosition) : null;
        return place == null ? -1.0 : place.distanceTo(link.place());
    }

    /** Its name and how it stands, for the top of its screen. */
    @Override
    public Component getDisplayName() {
        Component name = getBlockState().getBlock().getName();
        int energy = storedEnergy() * 100 / Math.max(1, energyCapacity());
        return target == null ? Component.translatable("container.void_reclaimer.railgun.unlinked", name, energy)
                : Component.translatable("container.void_reclaimer.railgun.linked", name, energy, Math.round(distanceTo(target)), Math.round(range()));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (target != null) {
            SensorLink.CODEC.encodeStart(NbtOps.INSTANCE, target).result().ifPresent(link -> tag.put(TARGET, link));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        target = tag.contains(TARGET) ? SensorLink.CODEC.parse(NbtOps.INSTANCE, tag.get(TARGET)).result().orElse(null) : null;
    }
}
