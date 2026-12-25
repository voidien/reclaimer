package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.hull.SlidingHatchBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.GyroscopeBlockEntity;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.IonThrusterBlockEntity;
import com.voidreclaimer.ship.RcsThrusterBlockEntity;
import com.voidreclaimer.station.HangarCradleBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A small carrier built of the hull pieces ({@link CarrierLayout}): a hangar with a pad of Hangar Cradles in the bow, a crew room and a bridge
 * for two, assembled and uncharged, with a shuttle of the pad's size waiting in front of its shut door.
 */
public final class CarrierExhibit implements Exhibit {
    private static final int MOST_BLOCKS = 2000;
    /** The pad is 5 by 5, and the door 5 high. */
    private static final int PAD_CELLS = 25;
    private static final int GATE_HEIGHT = 5;

    @Override
    public String id() {
        return "ship_carrier";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 9;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-13, -3, -26, 12, 20, 14);
    }

    @Override
    public boolean needsSable() {
        return true;
    }

    @Override
    public int testTicks() {
        return 900;
    }

    @Override
    public List<String> label() {
        return List.of("A carrier: hangar, crew room, bridge for two",
                "Put a Creative Energy block on the striped",
                "plate in the crew room, and one between the",
                "shuttle's two thrusters: all else is wired",
                "Click the hangar's door to open it, then fly",
                "the shuttle in slowly: the pad takes it",
                "The bridge is up the rungs, through a hatch:",
                "a Helm, and a Crew Station for a second hand");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(2));
    }

    @Override
    public void plan(Site site, Plan plan) {
        CarrierLayout carrier = CarrierLayout.carrier();
        List<Placed> shuttle = CarrierLayout.shuttle();
        plan.floor(11, 12);
        // The hull a tick before what hangs on it, or a piece whose wall is not there yet drops off.
        plan.blocks(carrier.hull());
        plan.waitTicks(1);
        plan.blocks(carrier.fittings());
        plan.blocks(shuttle);
        plan.then("join the pieces", at -> join(at, List.of(carrier.hull(), carrier.fittings())));
        plan.assemble(site.shipName(0), CarrierLayout.SEED, MOST_BLOCKS, null);
        plan.assemble(site.shipName(1), CarrierLayout.SHUTTLE, MOST_BLOCKS, null);
    }

    /** A hand's placing looks at what is beside a block; the builder's does not, so each piece and the door look now. */
    private static void join(Site site, List<List<Placed>> parts) {
        for (List<Placed> part : parts) {
            for (Placed placed : part) {
                BlockPos at = site.at(placed.at());
                BlockState state = site.level().getBlockState(at);
                BlockState joined = Block.updateFromNeighbourShapes(state, site.level(), at);
                if (joined != state) {
                    site.level().setBlock(at, joined, Block.UPDATE_ALL);
                }
            }
        }
        BlockPos gate = site.at(CarrierLayout.GATE);
        BlockState state = site.level().getBlockState(gate);
        state.getBlock().setPlacedBy(site.level(), gate, state, null, ItemStack.EMPTY);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        CarrierLayout layout = CarrierLayout.carrier();
        List<Placed> blocks = new ArrayList<>(layout.hull());
        blocks.addAll(layout.fittings());
        problems.addAll(CarrierLayout.unwired(blocks, CarrierLayout.SOCKET));
        problems.addAll(CarrierLayout.unwired(CarrierLayout.shuttle(), CarrierLayout.SHUTTLE_SOCKET));
        ServerSubLevel carrier = ShipRigs.one(site, 0, problems);
        ServerSubLevel shuttle = ShipRigs.one(site, 1, problems);
        if (carrier == null || shuttle == null) {
            return problems;
        }
        ShipRigs.builtOf(site.level(), carrier, withTop(blocks, CarrierLayout.HELM), CarrierLayout.HELM, problems);
        ShipRigs.builtOf(site.level(), shuttle, withTop(CarrierLayout.shuttle(), CarrierLayout.SHUTTLE_HELM), CarrierLayout.SHUTTLE_HELM, problems);
        ShipRigs.expect(site, carrier, HelmBlockEntity.class, 1, "Helms", problems).forEach(helm -> ShipRigs.at(site, helm, CarrierLayout.HELM, problems));
        ShipRigs.expect(site, shuttle, HelmBlockEntity.class, 1, "Helms", problems).forEach(helm -> ShipRigs.at(site, helm, CarrierLayout.SHUTTLE_HELM, problems));
        for (BlockPos seat : ShipRigs.blocksAboard(site.level(), carrier, state -> state.is(ModBlocks.CREW_STATION.get()))) {
            ShipRigs.at(site, seat, CarrierLayout.CREW, problems);
        }
        for (HangarCradleBlockEntity cradle : ShipRigs.expect(site, carrier, HangarCradleBlockEntity.class, PAD_CELLS, "Hangar Cradles", problems)) {
            if (cradle.region().cells().size() != PAD_CELLS) {
                problems.add("a cradle's pad has " + cradle.region().cells().size() + " cells, not " + PAD_CELLS);
                break;
            }
        }
        for (SlidingHatchBlockEntity gate : ShipRigs.expect(site, carrier, SlidingHatchBlockEntity.class, layout.count(ModBlocks.SLIDING_HATCH.get()), "Sliding Hatches", problems)) {
            if (gate.travel() != GATE_HEIGHT) {
                problems.add("the hangar's door slides " + gate.travel() + " blocks, not its height " + GATE_HEIGHT);
                break;
            }
        }
        uncharged(site, carrier, layout.count(ModBlocks.ION_THRUSTER.get()), layout.count(ModBlocks.RCS_THRUSTER.get()), layout.count(ModBlocks.GYROSCOPE.get()), problems);
        uncharged(site, shuttle, 2, 8, 1, problems);
        return problems;
    }

    /** {@code blocks} and the top a Helm at {@code helm} puts over itself. */
    private static List<Placed> withTop(List<Placed> blocks, BlockPos helm) {
        List<Placed> out = new ArrayList<>(blocks);
        out.add(new Placed(helm.above(), ModBlocks.HELM_TOP.get().defaultBlockState()));
        return out;
    }

    private static void uncharged(Site site, ServerSubLevel ship, int ions, int jets, int gyroscopes, List<String> problems) {
        long stored = 0;
        for (IonThrusterBlockEntity thruster : ShipRigs.expect(site, ship, IonThrusterBlockEntity.class, ions, "Ion Thrusters", problems)) {
            stored += thruster.storedEnergy();
        }
        for (RcsThrusterBlockEntity jet : ShipRigs.expect(site, ship, RcsThrusterBlockEntity.class, jets, "RCS jets", problems)) {
            stored += jet.storedEnergy();
        }
        for (GyroscopeBlockEntity gyroscope : ShipRigs.expect(site, ship, GyroscopeBlockEntity.class, gyroscopes, "Gyroscopes", problems)) {
            stored += gyroscope.storedEnergy();
        }
        if (stored != 0) {
            problems.add(ship.getName() + " holds " + stored + " FE: built uncharged");
        }
    }
}
