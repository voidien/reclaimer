package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.IonThrusterBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The station's Ponder rig as a station: a Station Core in a ring of casing and a Docking Clamp facing east with a lever on it,
 * assembled through {@link StationAssembly}. Its visitor is the Helm's rig turned to face west, assembled a tick later as its own ship
 * with its bow in the cell in front of the clamp, so the lever docks it at once; once docked, its Helm flies the whole station.
 */
public final class StationExhibit implements Exhibit {
    /** Where the station rig's lowest corner goes: the rig's x 0 to 2 is the station, and the clamp's front cell is x 0 here. */
    static final BlockPos RIG = new BlockPos(-3, 3, -2);
    static final BlockPos CORE = RIG.offset(1, 1, 2);
    static final BlockPos CLAMP = RIG.offset(2, 1, 2);
    static final BlockPos LEVER = CLAMP.above();
    /** The visitor's deck middle, under its Helm: its bow row is one block west, in front of the clamp. */
    static final BlockPos VISITOR = CLAMP.east(2);
    /** How far the visitor is set back from touching the station, in blocks: two ships pressed together would push apart. */
    private static final double GAP = 0.1;
    private static final int MOST_BLOCKS = 64;
    private static final int BODY_TICKS = 40;

    @Override
    public String id() {
        return "station";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 3;
    }

    @Override
    public int span() {
        return 2;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-16, -3, -14, 15, 12, 13);
    }

    @Override
    public boolean needsSable() {
        return true;
    }

    @Override
    public List<String> label() {
        return List.of("A station (Station Core) and a visiting ship",
                "Flip the lever on the Docking Clamp: the",
                "ship touching its face joins the station",
                "Docked, the ship's Helm flies the station:",
                "put the Creative Energy between its two",
                "Ion Thrusters first. Lever off: undocked",
                "Right-click the core: the station's chest",
                "Sneak-use the core: set it down as blocks");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(1));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(12, 12);
        plan.blocks(ShipRigs.parts(site, "station", BlockPos.ZERO, RIG, Rotation.NONE, at -> ShipRigs.abovePlate(at) && at.getX() <= 2));
        plan.then("assemble the station", StationExhibit::assembleStation);
        // The visitor's blocks go down only now: before, they would have touched the station and joined it.
        plan.blocks(ShipRigs.parts(site, "helm", IonShipExhibit.RIG_CENTRE, VISITOR, Rotation.COUNTERCLOCKWISE_90, ShipRigs::abovePlate));
        plan.assemble(site.shipName(1), VISITOR, MOST_BLOCKS, null);
        plan.until("the visitor's body", at -> body(at) != null, at -> { }, BODY_TICKS);
        plan.then("set the visitor off the clamp", StationExhibit::setBack);
    }

    private static void assembleStation(Site site) {
        if (!(site.level().getBlockEntity(site.at(CORE)) instanceof StationCoreBlockEntity core)) {
            throw new IllegalStateException("no Station Core at " + site.at(CORE));
        }
        core.setStationName(site.shipName(0));
        core.setOwner(site.owner());
        StationAssembly.Result result = StationAssembly.assemble(core);
        if (result != StationAssembly.Result.ASSEMBLED) {
            throw new IllegalStateException("the station did not assemble: " + result);
        }
    }

    @Nullable
    private static RigidBodyHandle body(Site site) {
        List<ServerSubLevel> visitors = ShipRigs.named(site.level(), site.shipName(1));
        if (visitors.isEmpty()) {
            return null;
        }
        RigidBodyHandle handle = RigidBodyHandle.of(visitors.get(0));
        return handle != null && handle.isValid() ? handle : null;
    }

    /** Moves the visitor a little east, so it is in the clamp's front cell but not pressed against the station. */
    private static void setBack(Site site) {
        RigidBodyHandle handle = body(site);
        if (handle == null) {
            throw new IllegalStateException("the visitor has no body to move");
        }
        ServerSubLevel visitor = ShipRigs.named(site.level(), site.shipName(1)).get(0);
        Vector3d at = new Vector3d(visitor.logicalPose().position()).add(GAP, 0, 0);
        handle.teleport(at, new Quaterniond(visitor.logicalPose().orientation()));
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        ServerSubLevel station = ShipRigs.one(site, 0, problems);
        ServerSubLevel visitor = ShipRigs.one(site, 1, problems);
        if (station != null) {
            for (StationCoreBlockEntity core : ShipRigs.expect(site, station, StationCoreBlockEntity.class, 1, "Station Cores", problems)) {
                if (core.ship() == null) {
                    problems.add("the Station Core is not on its station");
                }
                ShipRigs.at(site, core, CORE, problems);
            }
            for (DockingClampBlockEntity clamp : ShipRigs.expect(site, station, DockingClampBlockEntity.class, 1, "Docking Clamps", problems)) {
                if (clamp.isDocked()) {
                    problems.add("the clamp is already docked to " + clamp.dockedName());
                }
                ShipRigs.at(site, clamp, CLAMP, problems);
            }
            List<BlockState> levers = ShipRigs.blocksAboard(site.level(), station, state -> state.is(Blocks.LEVER)).stream()
                    .map(site.level()::getBlockState).toList();
            if (levers.size() != 1 || levers.get(0).getValue(LeverBlock.POWERED)) {
                problems.add("the station has " + levers + " aboard, not one lever, off");
            }
        }
        if (visitor != null) {
            ShipRigs.expect(site, visitor, HelmBlockEntity.class, 1, "Helms", problems).forEach(helm -> ShipRigs.at(site, helm, VISITOR.above(), problems));
            for (IonThrusterBlockEntity thruster : ShipRigs.expect(site, visitor, IonThrusterBlockEntity.class, 2, "Ion Thrusters", problems)) {
                if (thruster.storedEnergy() > 0) {
                    problems.add("an Ion Thruster holds " + thruster.storedEnergy() + " FE: built uncharged");
                }
            }
        }
        return problems;
    }
}
