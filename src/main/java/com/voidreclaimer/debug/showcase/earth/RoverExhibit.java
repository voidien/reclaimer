package com.voidreclaimer.debug.showcase.earth;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.RuinedTerrain;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.joml.Vector3dc;

/**
 * A rover of Offroad's wheels on Earth, near the airship (owner, 2026-11-16, {@code n1116r-rover-walker}): four Wheel Mounts with a Tire
 * each, their two axles turned the same way by one creative motor through a row of three cogwheels, under a deck of andesite casing,
 * assembled by Sable and standing on its wheels. Offroad is the Simulated Project's, whose code we do not read: its blocks are placed by
 * id and its tires put on with a click on a mount's front, as a player does. Built idle: the motor at 0 RPM.
 */
public final class RoverExhibit implements Exhibit {
    /** Its spot: in sector 10, north of the airship, on the way from the gate. */
    static final BlockPos SPOT = new BlockPos(128, RuinedTerrain.BASE_Y + 1, 24);
    public static final ResourceLocation MOUNT = ResourceLocation.fromNamespaceAndPath("offroad", "wheel_mount");
    public static final ResourceLocation TIRE = ResourceLocation.fromNamespaceAndPath("offroad", "tire");
    /** The axles' level, a block over the ground: a Tire reaches a block below its mount. */
    public static final int AXLE = 1;
    /** The motor, on the north axle's side of the middle cogwheel; it turns it, and it turns both axles the same way. */
    public static final BlockPos MOTOR = new BlockPos(0, AXLE, -1);
    /** The four mounts, each facing out from its axle's end: their tires go on that face. */
    public static final List<BlockPos> MOUNTS = List.of(new BlockPos(-1, AXLE, -2), new BlockPos(1, AXLE, -2),
            new BlockPos(-1, AXLE, 2), new BlockPos(1, AXLE, 2));
    private static final int MOST_BLOCKS = 64;

    @Override
    public String id() {
        return "earth_rover";
    }

    @Override
    public Wing wing() {
        return Wing.EARTH;
    }

    @Override
    public int slot() {
        return 5;
    }

    @Override
    public ResourceKey<Level> dimension() {
        return RuinedEarth.DIMENSION;
    }

    @Override
    public boolean needsSable() {
        return true;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-8, -6, -8, 8, 8, 8);
    }

    @Override
    public BlockPos slotAnchor(ShowcaseGrid grid) {
        return SPOT;
    }

    @Override
    public BlockPos anchor(ServerLevel level, BlockPos slotAnchor) {
        return slotAnchor.atY(EarthGround.surface(level, slotAnchor.getX(), slotAnchor.getZ()) + 1);
    }

    @Override
    public List<String> label() {
        return List.of("Rover: Offroad's Wheel Mounts and Tires",
                "Scroll the motor under the deck up: it rolls",
                "Redstone on a mount's side steers it,",
                "on its top brakes it",
                "Right-click a mount's front with a tire",
                "from the chest to change its wheel");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.of("offroad:small_tire", 4), Supplies.of("offroad:large_tire", 4), Supplies.of("offroad:monstrous_tire", 4),
                Supplies.of("minecraft:redstone_torch", 4), Supplies.of("minecraft:lever", 2));
    }

    /** The rover's blocks from the anchor, before it is assembled. Its tires go on afterwards ({@link #putTiresOn}). */
    public static List<Placed> blocks() {
        List<Placed> blocks = new ArrayList<>();
        Block mount = BuiltInRegistries.BLOCK.get(MOUNT);
        for (BlockPos at : MOUNTS) {
            Direction out = at.getZ() < 0 ? Direction.NORTH : Direction.SOUTH;
            blocks.add(new Placed(at, mount.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out)));
            // The axle from the mount back to the cogwheel row.
            blocks.add(new Placed(at.relative(out.getOpposite()), AllBlocks.SHAFT.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z)));
        }
        // Three cogwheels side by side: each turns the next the other way, so the two at the ends, on the axles, turn the same way.
        BlockState cog = AllBlocks.COGWHEEL.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int x = -1; x <= 1; x++) {
            blocks.add(new Placed(new BlockPos(x, AXLE, 0), cog));
        }
        blocks.add(new Placed(MOTOR, AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH)));
        BlockState casing = AllBlocks.ANDESITE_CASING.get().defaultBlockState();
        blocks.add(new Placed(new BlockPos(0, AXLE, 1), casing));
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                blocks.add(new Placed(new BlockPos(x, AXLE + 1, z), casing));
            }
        }
        return blocks;
    }

    /** Puts a Tire on each mount of a rover built at {@code anchor}, as {@code player} would: a click on the mount's front with one in hand. */
    public static void putTiresOn(ServerLevel level, BlockPos anchor, ServerPlayer player) {
        for (BlockPos rel : MOUNTS) {
            BlockPos at = anchor.offset(rel);
            Direction front = level.getBlockState(at).getValue(BlockStateProperties.HORIZONTAL_FACING);
            ItemStack tire = new ItemStack(BuiltInRegistries.ITEM.get(TIRE));
            player.setItemInHand(InteractionHand.MAIN_HAND, tire);
            player.gameMode.useItemOn(player, level, tire, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).relative(front, 0.5), front, at, false));
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    @Override
    public void plan(Site site, Plan plan) {
        EarthGround.regrow(plan, site, EarthGround.levelled(site, site.anchor().getY() - 1, new BlockPos(-8, 0, -8), new BlockPos(8, 0, 8)));
        plan.blocks(blocks());
        plan.then("stop the motor", at -> Plan.stopMotors(at, MOTOR, MOTOR));
        plan.then("put the tires on", at -> putTiresOn(at.level(), at.anchor(), FakePlayerFactory.getMinecraft(at.level())));
        plan.assemble(site.shipName(0), new BlockPos(0, AXLE, 0), MOST_BLOCKS, null);
        // It settles onto its wheels.
        plan.waitTicks(40);
    }

    @Override
    public TestScenes.View view(Site site) {
        return EarthGround.standing(site, 0, bounds().minZ() - 4, 0f, -15f);
    }

    @Nullable
    static ServerSubLevel ship(Site site) {
        SubLevelContainer container = SubLevelContainer.getContainer(site.level());
        if (container == null) {
            return null;
        }
        for (Object any : container.getAllSubLevels()) {
            if (any instanceof ServerSubLevel ship && !ship.isRemoved() && site.shipName(0).equals(ship.getName())) {
                return ship;
            }
        }
        return null;
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>(EarthGround.problems(site));
        ServerSubLevel ship = ship(site);
        if (ship == null) {
            problems.add("no ship named " + site.shipName(0));
            return problems;
        }
        int mounts = 0;
        int tired = 0;
        Block mount = BuiltInRegistries.BLOCK.get(MOUNT);
        for (BlockPos at : com.voidreclaimer.station.StationAssembly.blocksOf(site.level(), ship)) {
            if (site.level().getBlockState(at).is(mount)) {
                mounts++;
                var entity = site.level().getBlockEntity(at);
                // The tire a mount holds is in its saved data, under a key seen in a test (2026-11-16), not read from Offroad's code.
                if (entity != null && entity.saveWithoutMetadata(site.level().registryAccess()).getCompound("CurrentStack").getString("id").equals(TIRE.toString())) {
                    tired++;
                }
            }
            if (site.level().getBlockEntity(at) instanceof CreativeMotorBlockEntity motor && motor.generatedSpeed.getValue() != 0) {
                problems.add("the motor runs at " + motor.generatedSpeed.getValue() + " RPM");
            }
        }
        if (mounts != MOUNTS.size() || tired != MOUNTS.size()) {
            problems.add("the rover has " + mounts + " wheel mounts, " + tired + " with a tire");
        }
        Vector3dc at = ship.logicalPose().position();
        double dx = at.x() - (site.anchor().getX() + 0.5);
        double dz = at.z() - (site.anchor().getZ() + 0.5);
        double dy = at.y() - site.anchor().getY();
        if (Math.abs(dx) > 2 || Math.abs(dz) > 2 || dy < 0 || dy > AXLE + 3) {
            problems.add("the rover is not standing on its wheels: it is at " + at + " for an anchor at " + site.anchor().toShortString());
        }
        return problems;
    }
}
