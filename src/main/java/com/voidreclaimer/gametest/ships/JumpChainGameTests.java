package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.docking_connector.DockingConnectorBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import dev.simulated_team.simulated.content.blocks.spring.SpringBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A jump of a vessel with another hull joined to it by one of Simulated's blocks (the owner's yes on {@code n1221j-q-jump-joined-hulls},
 * 2026-12-22): the whole chain arrives, each hull where it was to the others and moving as it was, the joint whole; the landing has room for
 * all of it; and what refuses a jump aboard the vessel refuses it aboard any hull of the chain.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpChainGameTests {
    private static final String BATCH = "jump_chain";
    private static final int SPOOL = 20;
    /** How far each jump here goes, blocks along z. */
    private static final int WAY = 600;
    private static final BlockPos SWIVEL = new BlockPos(1_683_000, 230, 0);
    private static final BlockPos ROPE = new BlockPos(1_684_000, 230, 0);
    private static final BlockPos SPRING = new BlockPos(1_685_000, 230, 0);
    private static final BlockPos DOCK = new BlockPos(1_686_000, 230, 0);

    private JumpChainGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void afterJumps(ServerLevel level) {
        Config.JUMP_SPOOL_TICKS.set(Config.JUMP_SPOOL_TICKS.getDefault());
    }

    /** What a swivel bearing turns goes with the jump. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aJumpTakesWhatASwivelBearingTurns(GameTestHelper helper) {
        jumpsWhole(helper, SWIVEL, space -> {
            HeldDecks.Deck deck = HeldDecks.build(space, SWIVEL, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top, facing("swivel_bearing", Direction.UP), 3);
                level.setBlock(top.above(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            });
            find(space, deck.ship(), SwivelBearingBlockEntity.class).assemble();
            return deck;
        }, () -> true);
    }

    /** Two vessels on a rope jump as one, and so does what floats loose inside the second one's hull. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aJumpTakesAHullOnARope(GameTestHelper helper) {
        jumpsWhole(helper, ROPE, space -> roped(helper, space, ROPE), () -> true);
    }

    /** Two vessels with a spring between them jump as one. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aJumpTakesAHullOnASpring(GameTestHelper helper) {
        jumpsWhole(helper, SPRING, space -> {
            HeldDecks.Deck deck = HeldDecks.build(space, SPRING, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top.offset(1, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(2, 0, 0), facing("spring", Direction.EAST), 3);
            });
            HeldDecks.Deck other = HeldDecks.build(space, SPRING.east(8), 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.offset(-1, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(-2, 0, 0), facing("spring", Direction.WEST), 3);
            });
            SpringBlockEntity one = find(space, deck.ship(), SpringBlockEntity.class);
            SpringBlockEntity two = find(space, other.ship(), SpringBlockEntity.class);
            one.setPartnerPos(two.getBlockPos(), other.ship().getUniqueId());
            two.setPartnerPos(one.getBlockPos(), deck.ship().getUniqueId());
            one.setController(true);
            one.setDesiredLength(4.0);
            two.setDesiredLength(4.0);
            return deck;
        }, () -> true);
    }

    /** Two vessels locked by their docking connectors jump as one, still locked. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = BATCH)
    public static void aJumpTakesAHullOnADockingConnector(GameTestHelper helper) {
        DockingConnectorBlockEntity[] connector = new DockingConnectorBlockEntity[1];
        jumpsWhole(helper, DOCK, space -> {
            HeldDecks.Deck deck = HeldDecks.build(space, DOCK, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top.offset(2, 0, 0), facing("docking_connector", Direction.EAST), 3);
                level.setBlock(top.offset(1, 0, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            });
            HeldDecks.build(space, DOCK.east(7), 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.offset(-2, 0, 0), facing("docking_connector", Direction.WEST), 3);
                level.setBlock(top.offset(-1, 0, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            });
            connector[0] = find(space, deck.ship(), DockingConnectorBlockEntity.class);
            return deck;
        }, () -> connector[0].isLocked());
    }

    /** Two decks 14 apart along x, a rope between them, the first with a Helm and a Jump Drive. */
    private static HeldDecks.Deck roped(GameTestHelper helper, ServerLevel space, BlockPos at) {
        HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {
            JumpGoGameTests.helmAndDrive(level, top);
            level.setBlock(top, facing("rope_connector", Direction.UP), 3);
        });
        HeldDecks.Deck other = HeldDecks.build(space, at.east(14), 2, new Quaterniond(),
                (level, top) -> level.setBlock(top, facing("rope_connector", Direction.UP), 3));
        boolean tied = find(space, deck.ship(), RopeStrandHolderBlockEntity.class).getBehavior()
                .createRope(find(space, other.ship(), RopeStrandHolderBlockEntity.class).getBehavior(), false);
        helper.assertTrue(tied, "no rope was tied between the decks");
        return deck;
    }

    /** Builds a chain of two hulls at {@code at}, set going together. */
    private interface Rig {
        HeldDecks.Deck build(ServerLevel space);
    }

    /**
     * Builds {@code rig}, waits until {@code joined}, sets both hulls drifting and jumps the first {@link #WAY} blocks: both arrive, no
     * nearer and no farther from each other, moving as they did, still one chain, and an item floating over the second goes with it.
     */
    private static void jumpsWhole(GameTestHelper helper, BlockPos at, Rig rig, BooleanSupplier joined) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = at.offset(0, 0, WAY);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            HeldDecks.removeShipsNear(space, at, 40);
            HeldDecks.removeShipsNear(space, far, 40);
            JumpGoGameTests.clear(space, far, 24);
            HeldDecks.Deck deck = rig.build(space);
            helper.runAfterDelay(10, () -> JumpGoGameTests.waitUntil(helper, 300, joined, () -> {
                ServerSubLevel ship = deck.ship();
                List<ServerSubLevel> hulls = hulls(ship);
                helper.assertTrue(hulls.size() == 2, "the test needs two joined hulls, but the chain holds " + hulls.size());
                ServerSubLevel other = hulls.get(0) == ship ? hulls.get(1) : hulls.get(0);
                UUID id = ship.getUniqueId();
                TestEventListeners.JUMPS.remove(id);
                JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Config.JUMP_BUFFER.get());
                hulls.forEach(hull -> RigidBodyHandle.of(hull).addLinearAndAngularVelocity(new Vector3d(0, 0, 2), new Vector3d()));
                Vec3 above = middle(other).add(0, 1.0, 0);
                ItemEntity item = JumpGoGameTests.loose(space, new ItemEntity(space, 0, 0, 0, new ItemStack(Items.DIAMOND)), above);
                item.setNeverPickUp();
                Vec3 target = middle(ship).add(0, 0, WAY);
                JumpRefusal refused = Jumps.start(space, ship, space.dimension(), target, "Far", null);
                helper.assertTrue(refused == null, "the jump did not spool: " + refused);
                Vec3[] last = new Vec3[4];
                JumpGoGameTests.waitUntil(helper, 200, () -> {
                    if (Jumps.spooling(id) == null) {
                        return true;
                    }
                    last[0] = middle(other).subtract(middle(ship));
                    last[1] = HeldDecks.speedOf(ship);
                    last[2] = HeldDecks.speedOf(other);
                    last[3] = item.position().subtract(middle(ship));
                    return false;
                }, () -> {
                    String[] seen = {state("just after", ship, other, last, target, item)};
                    boolean whole = !other.isRemoved() && middle(other).subtract(middle(ship)).distanceTo(last[0]) < 0.25;
                    boolean asFast = HeldDecks.speedOf(ship).distanceTo(last[1]) < 0.25 && HeldDecks.speedOf(other).distanceTo(last[2]) < 0.25;
                    helper.runAfterDelay(20, () -> {
                        seen[0] += " | " + state("a second on", ship, other, last, target, item);
                        List<String> heard = TestEventListeners.JUMPS.getOrDefault(id, List.of());
                        VoidReclaimer.LOGGER.info("JUMPCHAIN {}: {}, heard {}", at.getX(), seen[0], heard);
                        boolean stillWhole = hulls(ship).size() == 2 && middle(other).subtract(middle(ship)).distanceTo(last[0]) < 1.0;
                        boolean stillJoined = joined.getAsBoolean();
                        double itemOff = item.position().z - above.z;
                        item.discard();
                        remove(space, hulls);
                        helper.assertTrue(heard.size() == 1 && heard.get(0).endsWith("riders 1"), "the jump, or what it carried, was not heard: " + heard + ", " + seen[0]);
                        helper.assertTrue(whole, "the joined hull did not keep its place to the vessel: " + seen[0]);
                        helper.assertTrue(asFast, "the hulls did not keep their speeds: " + seen[0]);
                        helper.assertTrue(stillWhole && stillJoined, "the hulls came apart after the jump: " + seen[0]);
                        helper.assertTrue(itemOff > WAY - 5, "what floated by the joined hull was left behind: " + seen[0]);
                        helper.succeed();
                    });
                });
            }));
        }));
    }

    private static String state(String when, ServerSubLevel ship, ServerSubLevel other, Vec3[] last, Vec3 target, ItemEntity item) {
        if (ship.isRemoved() || other.isRemoved()) {
            return when + ": the vessel gone " + ship.isRemoved() + ", the joined hull gone " + other.isRemoved();
        }
        return String.format(Locale.ROOT, "%s: the vessel %.2f from the target at %s, was %s; the joined hull at %s from it, was %s, speed %s, was %s; chain of %d; the item %s from the vessel, was %s",
                when, middle(ship).distanceTo(target), HeldDecks.speedOf(ship), last[1], middle(other).subtract(middle(ship)), last[0], HeldDecks.speedOf(other), last[2],
                hulls(ship).size(), item.position().subtract(middle(ship)), last[3]);
    }

    private static List<ServerSubLevel> hulls(ServerSubLevel ship) {
        return SubLevelHelper.getConnectedChain(ship).stream().map(ServerSubLevel.class::cast).toList();
    }

    private static void remove(ServerLevel space, List<ServerSubLevel> hulls) {
        for (ServerSubLevel hull : hulls) {
            if (!hull.isRemoved()) {
                SubLevelContainer.getContainer(space).removeSubLevel(hull, SubLevelRemovalReason.REMOVED);
            }
        }
    }

    private static Vec3 middle(ServerSubLevel ship) {
        Vector3d at = ship.logicalPose().position();
        return new Vec3(at.x, at.y, at.z);
    }

    private static BlockState facing(String simulated, Direction way) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("simulated", simulated)).defaultBlockState()
                .setValue(BlockStateProperties.FACING, way);
    }

    private static <T> T find(ServerLevel space, ServerSubLevel ship, Class<T> kind) {
        for (BlockEntity entity : Ships.entitiesOf(space, ship)) {
            if (kind.isInstance(entity)) {
                return kind.cast(entity);
            }
        }
        throw new AssertionError("no " + kind.getSimpleName() + " aboard " + ship.getName());
    }
}
