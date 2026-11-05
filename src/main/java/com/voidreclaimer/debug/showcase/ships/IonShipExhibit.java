package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.ship.GyroscopeBlockEntity;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.IonThrusterBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;

/**
 * The Helm's Ponder rig as a ship, assembled and uncharged: a deck of casing, a Helm facing north, two Ion Thrusters at the stern and a
 * Gyroscope in the deck. The cell between the two thrusters touches both and the Gyroscope, so one Creative Energy block there charges all.
 */
public final class IonShipExhibit implements Exhibit {
    /** The rig's middle, the deck block under the Helm, and where it stands. */
    static final BlockPos RIG_CENTRE = new BlockPos(2, 1, 2);
    static final BlockPos SHIP = new BlockPos(0, 4, 0);
    private static final int MOST_BLOCKS = 64;

    @Override
    public String id() {
        return "ship_ion";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 1;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-12, -3, -14, 11, 12, 13);
    }

    @Override
    public boolean needsSable() {
        return true;
    }

    @Override
    public List<String> label() {
        return List.of("An ion ship: Helm, two Ion Thrusters and",
                "a Gyroscope. No fuel, no shaft: Forge Energy",
                "Put the Creative Energy block between the",
                "two thrusters at the stern: it charges both",
                "and the Gyroscope in front of it",
                "Sit at the Helm: WASD, space, shift move it,",
                "the mouse turns it with the Gyroscope",
                "Weaker than chemical, and it never refuels");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(1));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(10, 12);
        plan.blocks(ShipRigs.parts(site, "helm", RIG_CENTRE, SHIP, Rotation.NONE, ShipRigs::abovePlate));
        plan.assemble(site.shipName(0), SHIP, MOST_BLOCKS, null);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        var ship = ShipRigs.one(site, 0, problems);
        if (ship == null) {
            return problems;
        }
        ShipRigs.expect(site, ship, HelmBlockEntity.class, 1, "Helms", problems).forEach(helm -> ShipRigs.at(site, helm, SHIP.above(), problems));
        for (IonThrusterBlockEntity thruster : ShipRigs.expect(site, ship, IonThrusterBlockEntity.class, 2, "Ion Thrusters", problems)) {
            if (thruster.storedEnergy() > 0) {
                problems.add("an Ion Thruster holds " + thruster.storedEnergy() + " FE: built uncharged");
            }
        }
        for (GyroscopeBlockEntity gyroscope : ShipRigs.expect(site, ship, GyroscopeBlockEntity.class, 1, "Gyroscopes", problems)) {
            if (gyroscope.storedEnergy() > 0) {
                problems.add("the Gyroscope holds " + gyroscope.storedEnergy() + " FE: built uncharged");
            }
        }
        return problems;
    }
}
