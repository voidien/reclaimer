package com.voidreclaimer.ship;

import com.voidreclaimer.network.CrewControlsPayload;
import com.voidreclaimer.network.HelmReadoutPayload;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.station.DockingClampBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Crew Station: a chair whose sitter rides the vessel as the pilot does (the Helm's own {@link HelmSeat}), is sent what the Helm sends
 * its pilot, and can fly it once they have the controls ({@link CrewControls}). It works with the nearest Helm of its own vessel; on a
 * vessel with none, or on no vessel, it is a seat and nothing more. It saves nothing.
 */
public class CrewStationBlockEntity extends BlockEntity implements ShipChair {
    /** How often a seated station looks for its Helm again, in ticks: one built or broken meanwhile, a vessel docked or let go. */
    private static final int LINK_TICKS = 20;

    @Nullable
    private HelmSeat seat;
    /** The Helm it works with, while someone sits here, or null. */
    @Nullable
    private BlockPos link;
    private long lookedAt = -LINK_TICKS;
    private final CrewControls.Told told = new CrewControls.Told();

    public CrewStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CREW_STATION.get(), pos, state);
    }

    @Override
    public boolean seat(Player player) {
        if (!(level instanceof ServerLevel server) || sitter() != null) {
            return false;
        }
        HelmSeat taken = HelmSeat.sit(server, worldPosition, player);
        if (taken == null) {
            return false;
        }
        seat = taken;
        return true;
    }

    /** Who sits here, or null. */
    @Nullable
    public Player sitter() {
        if (level == null) {
            return null;
        }
        if (seat == null || seat.isRemoved() || !seat.helmPos().equals(worldPosition)) {
            seat = HelmSeats.of(level, worldPosition);
        }
        return seat != null && seat.getFirstPassenger() instanceof Player player ? player : null;
    }

    /** Whether whoever sits here flies the vessel. */
    public boolean flies() {
        Player sitter = sitter();
        return sitter != null && CrewControls.flownBy(sitter) != null;
    }

    /**
     * The Helm this station works with: the one its sitter flies, else the nearest of its own vessel, or null. While docked, the vessel
     * stands among the station's blocks, so only a Helm held by the same Docking Clamp counts, or by none if this one is not held.
     */
    @Nullable
    public HelmBlockEntity helm() {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        if (sitter() != null && seat.flies() != null && server.getBlockEntity(seat.flies()) instanceof HelmBlockEntity flown) {
            return flown;
        }
        ServerSubLevel ship = Ships.shipAt(server, worldPosition);
        if (ship == null) {
            return null;
        }
        if (server.getGameTime() - lookedAt < LINK_TICKS) {
            if (link == null) {
                return null;
            }
            // A Helm gone meanwhile, or no longer of this vessel, is looked for again at once.
            if (server.getBlockEntity(link) instanceof HelmBlockEntity known && Ships.shipAt(server, link) == ship) {
                return known;
            }
        }
        HelmBlockEntity found = nearestHelm(server, ship);
        link = found == null ? null : found.getBlockPos();
        lookedAt = server.getGameTime();
        return found;
    }

    @Nullable
    private HelmBlockEntity nearestHelm(ServerLevel server, ServerSubLevel ship) {
        List<HelmBlockEntity> helms = new ArrayList<>();
        List<DockingClampBlockEntity> clamps = new ArrayList<>();
        for (BlockEntity entity : Ships.entitiesOf(server, ship)) {
            if (entity instanceof HelmBlockEntity helm) {
                helms.add(helm);
            } else if (entity instanceof DockingClampBlockEntity clamp) {
                clamps.add(clamp);
            }
        }
        HelmBlockEntity best = null;
        for (HelmBlockEntity helm : helms) {
            BlockPos at = helm.getBlockPos();
            if (clamps.stream().anyMatch(clamp -> clamp.holds(at) != clamp.holds(worldPosition))) {
                continue;
            }
            if (best == null) {
                best = helm;
                continue;
            }
            int nearer = Double.compare(at.distSqr(worldPosition), best.getBlockPos().distSqr(worldPosition));
            if (nearer < 0 || nearer == 0 && at.compareTo(best.getBlockPos()) < 0) {
                best = helm;
            }
        }
        return best;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, CrewStationBlockEntity station) {
        if (!(station.sitter() instanceof ServerPlayer sitter)) {
            station.told.forget();
            return;
        }
        HelmBlockEntity helm = station.helm();
        if (helm == null) {
            station.told.tell(sitter, CrewControlsPayload.seatOnly(pos), level.getGameTime());
            return;
        }
        // The one flying is told by the Helm itself, as any pilot is.
        if (!station.flies()) {
            PacketDistributor.sendToPlayer(sitter, new HelmReadoutPayload(helm.readout()));
        }
        station.told.tell(sitter, helm.controls().view(pos, sitter), level.getGameTime());
    }
}
