package com.voidreclaimer.railgun;

import com.voidreclaimer.api.event.RailgunFiredEvent;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.common.NeoForge;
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
    private static final String LINKED_BY = "linked_by";
    private static final String RELOAD_UNTIL = "reload_until";
    private static final String POWERED = "powered";
    private static final int TICKS_PER_SECOND = 20;

    private final IItemHandler items = new InvWrapper(crate());
    @Nullable
    private SensorLink target;
    @Nullable
    private UUID linkedBy;
    private long reloadUntil;
    private boolean powered;
    /** Whether {@link #powered} has been read or worked out yet: false only in one just placed. */
    private boolean known;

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

    /** Links it to {@code target}, for {@code by}: a crate that isn't caught is theirs to fetch. */
    public void setTarget(SensorLink target, @Nullable UUID by) {
        linkedBy = by;
        setTarget(target);
    }

    /** Why it can't fire now, as a word for a computer, or null when it can. */
    @Nullable
    public String blocked() {
        if (load() == 0) {
            return "empty";
        }
        if (target == null) {
            return "no_target";
        }
        if (level == null) {
            return "out_of_range";
        }
        if (!target.catcher().dimension().equals(level.dimension())) {
            // A Catcher in the other world is in reach through a live relay launched for this pair, however far: the relay passes it down.
            if (relay().isEmpty()) {
                return "out_of_range";
            }
        } else {
            double distance = distanceTo(target);
            if (distance < 0.0 || distance > range()) {
                return "out_of_range";
            }
        }
        if (storedEnergy() < Config.RAILGUN_SHOT_FE.get()) {
            return "no_energy";
        }
        return level.getGameTime() < reloadUntil ? "reloading" : null;
    }

    @Override
    protected String goggleState() {
        String blocked = blocked();
        return "railgun." + (blocked == null ? "ready" : blocked);
    }

    /** Fires all it holds at its Catcher, and returns why it didn't, or null when it went. */
    @Nullable
    public String fire() {
        String blocked = blocked();
        if (blocked != null || !(level instanceof ServerLevel server)) {
            return blocked;
        }
        if (NeoForge.EVENT_BUS.post(new RailgunFiredEvent(server, worldPosition, target.catcher().pos(), load())).isCanceled()) {
            return "refused";
        }
        Optional<CargoRelay> relay = relay();
        ServerLevel catcherLevel = relay.isPresent() ? server.getServer().getLevel(target.catcher().dimension()) : server;
        if (catcherLevel == null) {
            return "out_of_range";
        }
        // Through a relay the crate flies as far as the gun reaches, up to the relay and down again.
        double distance = relay.isPresent() ? range() : distanceTo(target);
        Vec3 from = Ships.worldCentre(server, worldPosition);
        spend(Config.RAILGUN_SHOT_FE.get());
        reloadUntil = server.getGameTime() + Config.RAILGUN_RELOAD_SECONDS.get() * TICKS_PER_SECOND;
        RailgunFlights.launch(catcherLevel, takeAll(server), target, linkedBy, from, RailgunMath.flightTicks(distance, Config.RAILGUN_SPEED.get()),
                relay.map(CargoRelay::id).orElse(null));
        setChanged();
        server.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 3.0f, 0.5f);
        return null;
    }

    /** Placed against a signal already on, it takes that as the way things are, and only a signal that comes on later fires it. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (!known && level != null && !level.isClientSide()) {
            powered = level.hasNeighborSignal(worldPosition);
            known = true;
        }
    }

    /** A redstone signal: it fires as one comes on, and not again until it has gone off. */
    void signal(boolean on) {
        if (on && !powered) {
            fire();
        }
        if (on != powered) {
            powered = on;
            setChanged();
        }
    }

    /** How far it reaches now, in blocks: just under what a relay does at this Dyson tier, as far as a Helper Drone can be reached by signal. */
    public double range() {
        return level == null || level.getServer() == null ? 0.0 : Signal.relayRange(level.getServer()) * Config.RAILGUN_RANGE_SHARE.get();
    }

    /** The live relay its shots to a Catcher in the other world go through, if one is in orbit for this pair; none for a Catcher in its own world. */
    public Optional<CargoRelay> relay() {
        if (target == null || level == null || level.getServer() == null || target.catcher().dimension().equals(level.dimension())) {
            return Optional.empty();
        }
        return CargoRelays.linking(level.getServer(), GlobalPos.of(level.dimension(), worldPosition), target.catcher());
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
        if (linkedBy != null) {
            tag.putUUID(LINKED_BY, linkedBy);
        }
        tag.putLong(RELOAD_UNTIL, reloadUntil);
        tag.putBoolean(POWERED, powered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        target = tag.contains(TARGET) ? SensorLink.CODEC.parse(NbtOps.INSTANCE, tag.get(TARGET)).result().orElse(null) : null;
        linkedBy = tag.hasUUID(LINKED_BY) ? tag.getUUID(LINKED_BY) : null;
        reloadUntil = tag.getLong(RELOAD_UNTIL);
        powered = tag.getBoolean(POWERED);
        known = true;
    }
}
