package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.ship.motion.ShipKeeper;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.HangarCradleBlock;
import com.voidreclaimer.station.HangarCradleBlockEntity;
import com.voidreclaimer.station.HangarRules.Status;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A hangar for a test: a carrier, or a station, of an iron floor with a pad of Hangar Cradles on it, 5 by 7, and a thruster, and a shuttle over it, three blocks
 * wide and five long with a Helm and a chest of 5 diamonds aboard. {@link #put} sets the shuttle over the pad as a pilot would have brought it.
 */
public final class HangarRig {
    /** The pad's sides, along the carrier's x and z. */
    public static final int WIDE = 5, DEEP = 7;
    private static final int LOAD = 5;

    private final GameTestHelper helper;
    public final ServerLevel space;
    private final BlockPos pos;
    public final String carrier;
    public final String shuttle;
    /** The pad faces up, or down from a ceiling: a gap is counted off its face. */
    private final Direction facing;

    /** A ship that carries a pad facing up. */
    public HangarRig(GameTestHelper helper, BlockPos pos) {
        this(helper, pos, false, Direction.UP, WIDE);
    }

    private HangarRig(GameTestHelper helper, BlockPos pos, Direction facing) {
        this.helper = helper;
        this.space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        this.pos = pos;
        this.facing = facing;
        String name = "vr_test_" + pos.getX() + "_" + pos.getZ();
        this.carrier = name + "_carrier";
        this.shuttle = name + "_shuttle";
    }

    /** Lays a piston along the shuttle's keel, still by itself, which pushes a gold block a block on over the keel; the rig given back works it. */
    DockRig pistonOnTheShuttle() {
        BlockPos pole = Ships.entitiesOf(space, ship(shuttle)).stream().filter(ChestBlockEntity.class::isInstance).findFirst().orElseThrow().getBlockPos().west().south(4);
        space.setBlockAndUpdate(pole, com.simibubi.create.AllBlocks.PISTON_EXTENSION_POLE.getDefaultState()
                .setValue(com.simibubi.create.content.contraptions.piston.PistonExtensionPoleBlock.FACING, Direction.NORTH));
        space.setBlockAndUpdate(pole.north(), com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState()
                .setValue(com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock.FACING, Direction.NORTH));
        space.setBlockAndUpdate(pole.north(2), Blocks.GOLD_BLOCK.defaultBlockState());
        return new DockRig(helper, space, shuttle);
    }

    /** The hangar an earlier run built at {@code pos}, with its pad facing up. */
    public static HangarRig found(GameTestHelper helper, BlockPos pos) {
        return new HangarRig(helper, pos, Direction.UP);
    }

    /**
     * Builds both at {@code pos}, the pad's lowest corner, in chunks held for the test. {@code station}: the carrier is assembled by an
     * Anchor. {@code facing} is up or down, and {@code wide} the pad's side along x.
     */
    public HangarRig(GameTestHelper helper, BlockPos pos, boolean station, Direction facing, int wide) {
        this(helper, pos, facing);
        BlockState cradle = ModBlocks.HANGAR_CRADLE.get().defaultBlockState().setValue(HangarCradleBlock.FACING, facing);
        List<BlockPos> blocks = new ArrayList<>();
        if (station) {
            // The Anchor stands beside the floor, which touches the one stone of its deck.
            BlockPos anchor = pos.offset(-2, -1, 0);
            var built = StationRigs.anchorStation(space.getServer(), space, anchor, carrier, 1, (level, top) -> {
                floor(blocks, cradle, wide);
            });
            helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
        } else {
            AeronauticsGameTests.clearArea(space.getServer(), space, pos.offset(2, 2, 3));
            floor(blocks, cradle, wide);
            assemble(carrier, blocks);
        }
        // Built well clear of the pad; put() brings it.
        BlockPos keel = pos.offset(1, 6, 1);
        blocks.clear();
        for (BlockPos at : BlockPos.betweenClosed(keel, keel.offset(2, 0, 4))) {
            space.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            blocks.add(at.immutable());
        }
        BlockPos chest = keel.offset(1, 1, 0);
        space.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) space.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, LOAD));
        BlockPos helm = keel.offset(1, 1, 2);
        space.setBlockAndUpdate(helm, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.SOUTH));
        blocks.addAll(List.of(chest, helm, helm.above()));
        // For a rope, on top of the chest.
        BlockPos hook = chest.above();
        space.setBlockAndUpdate(hook, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("simulated", "rope_connector"))
                .defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        blocks.add(hook);
        assemble(shuttle, blocks);
    }

    private void floor(List<BlockPos> blocks, BlockState cradle, int wide) {
        int under = -facing.getStepY();
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, under, -1), pos.offset(wide, under, DEEP))) {
            space.setBlockAndUpdate(at, Blocks.IRON_BLOCK.defaultBlockState());
            blocks.add(at.immutable());
        }
        // A thruster that needs no fuel, for a Helm aboard to fire, pushing toward z as the shuttle's Helm faces.
        BlockPos thruster = pos.offset(0, under, -2);
        space.setBlockAndUpdate(thruster, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("createpropulsion", "creative_thruster"))
                .defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        blocks.add(thruster);
        for (BlockPos at : BlockPos.betweenClosed(pos, pos.offset(wide - 1, 0, DEEP - 1))) {
            space.setBlockAndUpdate(at, cradle);
            blocks.add(at.immutable());
        }
    }

    private ServerSubLevel assemble(String name, List<BlockPos> blocks) {
        BlockPos min = blocks.getFirst(), max = min;
        for (BlockPos at : blocks) {
            min = BlockPos.min(min, at);
            max = BlockPos.max(max, at);
        }
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, blocks.getFirst(), blocks, new BoundingBox3i(min, max));
        helper.assertTrue(ship != null, "no ship named " + name);
        ship.setName(name);
        return ship;
    }

    private static Vec3 middleOf(ServerSubLevel ship) {
        var box = ship.getPlot().getBoundingBox();
        return new Vec3((box.minX() + box.maxX() + 1) / 2.0, (box.minY() + box.maxY() + 1) / 2.0, (box.minZ() + box.maxZ() + 1) / 2.0);
    }

    /** The ship named {@code name}, which must be there. */
    public ServerSubLevel ship(String name) {
        ServerSubLevel ship = StationGameTests.shipNamed(space, name);
        helper.assertTrue(ship != null, "no ship named " + name);
        return ship;
    }

    public boolean flies(String name) {
        return StationGameTests.shipNamed(space, name) != null;
    }

    /** The pad's cradles, the lowest first. */
    public List<HangarCradleBlockEntity> cradles() {
        return cradles(carrier);
    }

    /** The pad's cradles aboard {@code name}: a station the carrier docked to has them. */
    public List<HangarCradleBlockEntity> cradles(String name) {
        return Ships.entitiesOf(space, ship(name)).stream().filter(HangarCradleBlockEntity.class::isInstance).map(HangarCradleBlockEntity.class::cast)
                .sorted(java.util.Comparator.comparing(HangarCradleBlockEntity::getBlockPos)).toList();
    }

    /** A cradle in the middle of the pad, as good as any to ask. */
    public HangarCradleBlockEntity cradle() {
        List<HangarCradleBlockEntity> all = cradles();
        helper.assertTrue(!all.isEmpty(), "no cradle aboard " + carrier);
        return all.get(all.size() / 2);
    }

    public void assertStatus(Status want) {
        Status is = cradle().padStatus();
        helper.assertTrue(is == want, "not " + want + ": " + how());
    }

    /** What the pad does and where the shuttle is, for a test's message. */
    public String how() {
        return "the pad is " + cradle().padStatus() + (flies(shuttle) ? ", the shuttle " + off() + " off it, going " + past() + " past it" : "") + ", the carrier at "
                + HeldDecks.speedOf(ship(carrier));
    }

    /** What a comparator reads of every cradle: one number, or the test fails. */
    public int signal() {
        List<Integer> read = cradles().stream().map(cradle -> space.getBlockState(cradle.getBlockPos()).getAnalogOutputSignal(space, cradle.getBlockPos())).distinct().toList();
        helper.assertTrue(read.size() == 1, "the pad's cradles read " + read);
        return read.getFirst();
    }

    public HelmBlockEntity helm() {
        String aboard = flies(shuttle) ? shuttle : carrier;
        return Ships.entitiesOf(space, ship(aboard)).stream().filter(HelmBlockEntity.class::isInstance).map(HelmBlockEntity.class::cast).findFirst().orElseThrow();
    }

    /** How many diamonds are in the shuttle's chest, aboard {@code name}. */
    public int load(String name) {
        return Ships.entitiesOf(space, ship(name)).stream().filter(ChestBlockEntity.class::isInstance).map(ChestBlockEntity.class::cast)
                .mapToInt(chest -> chest.countItem(Items.DIAMOND)).sum();
    }

    /** Whether the shuttle's whole load is aboard {@code name}, and nowhere else. */
    public void assertLoad(String name) {
        helper.assertTrue(load(name) == LOAD, load(name) + " of " + LOAD + " diamonds aboard " + name);
    }

    /** The middle of the pad's face, in the carrier's plot. */
    public Vec3 padMiddle() {
        List<HangarCradleBlockEntity> all = cradles();
        Vec3 low = Vec3.atLowerCornerOf(all.getFirst().getBlockPos()), high = Vec3.atLowerCornerOf(all.getLast().getBlockPos());
        return low.add(high).scale(0.5).add(0.5, facing == Direction.UP ? 1 : 0, 0.5);
    }

    /** Where the shuttle's middle is, off the pad's middle, in the carrier's frame: up is y. */
    public Vec3 off() {
        return ship(carrier).logicalPose().transformPositionInverse(ship(shuttle).logicalPose().transformPosition(middleOf(ship(shuttle)))).subtract(padMiddle());
    }

    /** How fast the shuttle goes against the carrier's own speed where it is, in the carrier's frame, in blocks a second. */
    public Vec3 past() {
        ServerSubLevel ship = ship(shuttle), under = ship(carrier);
        Vector3d speed = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d());
        Vec3 carried = carried(ShipHistory.centreOfMass(ship));
        Vector3d past = new Quaterniond(under.logicalPose().orientation()).conjugate().transform(speed.sub(carried.x, carried.y, carried.z));
        return new Vec3(past.x, past.y, past.z);
    }

    private Vec3 carried(Vec3 point) {
        ServerSubLevel under = ship(carrier);
        RigidBodyHandle body = RigidBodyHandle.of(under);
        Vector3d speed = body.getLinearVelocity(new Vector3d()), spin = body.getAngularVelocity(new Vector3d());
        return new Vec3(speed.x, speed.y, speed.z).add(new Vec3(spin.x, spin.y, spin.z).cross(point.subtract(ShipHistory.centreOfMass(under))));
    }

    /**
     * Puts the shuttle {@code gap} blocks off the pad, {@code aside} of its middle, turned {@code yaw} and leaned {@code lean} degrees in the
     * carrier's frame, going with the carrier and {@code past} blocks a second faster along its x.
     */
    public void put(double gap, double aside, double yaw, double lean, double past) {
        // All three steps go between two looks of the pad, or it would find the shuttle still.
        if (space.getGameTime() % HangarCradleBlockEntity.LOOK_TICKS >= HangarCradleBlockEntity.LOOK_TICKS - 2) {
            helper.runAfterDelay(1, () -> put(gap, aside, yaw, lean, past));
            return;
        }
        ServerSubLevel ship = ship(shuttle), under = ship(carrier);
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        // Stopped first, moved a tick later and set going the tick after: the precision corrector puts a ship that has a speed back in the
        // step it is moved.
        speed(ship, Vec3.ZERO, new Vector3d());
        helper.runAfterDelay(1, () -> {
            Quaterniond turn = new Quaterniond(under.logicalPose().orientation()).rotateY(Math.toRadians(yaw)).rotateX(Math.toRadians(lean));
            Vec3 to = under.logicalPose().transformPosition(padMiddle().add(aside, (gap + 1.5) * facing.getStepY(), 0));
            var at = ship.logicalPose().position();
            Vec3 now = ship.logicalPose().transformPosition(middleOf(ship));
            // The body is placed by its own middle, which need not be the middle of its blocks.
            Vector3d arm = new Quaterniond(ship.logicalPose().orientation()).conjugate().transform(new Vector3d(now.x - at.x(), now.y - at.y(), now.z - at.z()));
            turn.transform(arm);
            body.teleport(new Vector3d(to.x - arm.x, to.y - arm.y, to.z - arm.z), turn);
            helper.runAfterDelay(1, () -> {
                Vector3d faster = new Quaterniond(under.logicalPose().orientation()).transform(new Vector3d(past, 0, 0));
                speed(ship, carried(ShipHistory.centreOfMass(ship)).add(faster.x, faster.y, faster.z), RigidBodyHandle.of(under).getAngularVelocity(new Vector3d()));
            });
        });
    }

    private static void speed(ServerSubLevel ship, Vec3 speed, Vector3d spin) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        body.addLinearAndAngularVelocity(new Vector3d(speed.x, speed.y, speed.z).sub(body.getLinearVelocity(new Vector3d())), spin.sub(body.getAngularVelocity(new Vector3d())));
        ShipKeeper.letRest(ship, true, true);
    }

    /** Fails unless the shuttle lies on the pad, wholly: each stone of its keel has a cradle under it, or two blocks over it for a pad facing down. */
    public void assertOnThePad() {
        int keel = facing == Direction.UP ? 0 : 2;
        long over = StationAssembly.blocksOf(space, ship(carrier)).stream().filter(at -> space.getBlockState(at).is(Blocks.STONE)
                && space.getBlockState(at.relative(facing.getOpposite(), keel + 1)).getBlock() instanceof HangarCradleBlock).count();
        helper.assertTrue(over == 15, over + " of the shuttle's 15 keel blocks lie over the pad");
    }

    /** Takes both away. */
    public void remove() {
        for (String name : List.of(shuttle, carrier)) {
            if (flies(name)) {
                StationRigs.remove(space.getServer(), space, pos, name);
            }
        }
    }
}
