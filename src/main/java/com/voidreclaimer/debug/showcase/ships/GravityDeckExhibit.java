package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.GravityGeneratorBlock;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Walking on a vessel (held bodies, 2026-11-05 to 11-08): a 9 x 9 iron deck with a wall and a ladder along its far (south) edge and a
 * Gravity Generator in a near corner, assembled and turned 30 degrees about x toward the visitor, so its floor is plainly not the world's. Built uncharged: one Creative
 * Energy block set beside the generator turns its field on, and a body that lands on the deck walks on it and climbs the ladder.
 */
public final class GravityDeckExhibit implements Exhibit {
    static final BlockPos SHIP = new BlockPos(0, 5, 0);
    static final int HALF = 4;
    static final int WALL_HEIGHT = 3;
    static final BlockPos GENERATOR = SHIP.offset(HALF - 1, 1, -HALF + 1);
    static final double TILT_DEGREES = 30;
    private static final int MOST_BLOCKS = 200;

    @Override
    public String id() {
        return "gravity_deck";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 7;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-12, -3, -14, 11, 14, 13);
    }

    @Override
    public boolean needsSable() {
        return true;
    }

    @Override
    public List<String> label() {
        return List.of("Gravity Generator: walk on a vessel",
                "A deck turned 30 degrees, with a wall and",
                "a ladder. Set the Creative Energy block",
                "beside the generator in its corner: its",
                "field pulls toward the deck, whichever way",
                "the vessel turns. Land on it and you walk",
                "it, climb the ladder and fall back to it.",
                "Goggles show its field, range and charge.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(1), Supplies.of("create:goggles", 1));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(10, 12);
        plan.blocks(layout());
        plan.assemble(site.shipName(0), SHIP, MOST_BLOCKS, ship -> {
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            handle.teleport(new Vector3d(ship.logicalPose().position()), new Quaterniond().rotateX(Math.toRadians(-TILT_DEGREES)));
        });
    }

    /** The deck, the wall and ladder on its south edge, and the generator facing up in the north-east corner. */
    static List<Placed> layout() {
        List<Placed> blocks = new ArrayList<>();
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                blocks.add(new Placed(SHIP.offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState()));
            }
            for (int y = 1; y <= WALL_HEIGHT; y++) {
                blocks.add(new Placed(SHIP.offset(x, y, HALF), Blocks.IRON_BLOCK.defaultBlockState()));
            }
        }
        for (int y = 1; y <= WALL_HEIGHT; y++) {
            blocks.add(new Placed(SHIP.offset(-2, y, HALF - 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH)));
        }
        blocks.add(new Placed(GENERATOR, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(GravityGeneratorBlock.FACING, Direction.UP)));
        return blocks;
    }

    /** From above the near edge, looking down onto the deck as it leans toward the visitor. */
    @Override
    public com.voidreclaimer.debug.TestScenes.View view(Site site) {
        BlockPos at = site.anchor().offset(0, 14, bounds().minZ() - 4);
        return new com.voidreclaimer.debug.TestScenes.View(Vec3.atBottomCenterOf(at), 0f, 35f);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        var ship = ShipRigs.one(site, 0, problems);
        if (ship == null) {
            return problems;
        }
        for (GravityGeneratorBlockEntity generator : ShipRigs.expect(site, ship, GravityGeneratorBlockEntity.class, 1, "Gravity Generators", problems)) {
            if (generator.energy().getEnergyStored() > 0) {
                problems.add("the Gravity Generator holds " + generator.energy().getEnergyStored() + " FE: built uncharged");
            }
        }
        if (ShipRigs.blocksAboard(site.level(), ship, state -> state.is(Blocks.LADDER)).size() != WALL_HEIGHT) {
            problems.add("the deck has no ladder of " + WALL_HEIGHT);
        }
        Vec3 up = ship.logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
        if (Math.abs(up.y - Math.cos(Math.toRadians(TILT_DEGREES))) > 0.05) {
            problems.add("the deck's up is " + up + ", not turned " + TILT_DEGREES + " degrees");
        }
        return problems;
    }
}
