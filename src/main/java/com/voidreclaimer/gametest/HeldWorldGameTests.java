package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Bodies held in the world's own frame ({@code Holds.WORLD}, held bodies plan step 3.3): among the world's blocks, where no ship is. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldWorldGameTests {
    private HeldWorldGameTests() {}

    private static final double PULL = 0.08;

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** Empties the space round {@code pos} and stands a 5 x 5 stone wall there, its east face at {@code pos.getX() + 1}. */
    private static void wall(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(0, -2, -2), pos.offset(0, 2, 2))) {
            level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
        }
    }

    private static void unbuild(ServerLevel level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(0, -2, -2), pos.offset(0, 2, 2))) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** A pig {@code off} blocks east of the wall's face, held in the world's frame with east as its up. */
    private static Entity pigOffTheWall(ServerLevel level, BlockPos pos, double off) {
        Entity pig = EntityType.PIG.create(level);
        pig.moveTo(pos.getX() + 1.0 + off, pos.getY() + 0.5, pos.getZ() + 0.5, 0f, 0f);
        ((Mob) pig).goalSelector.removeAllGoals(goal -> true);
        level.addFreshEntity(pig);
        Holds.holdInWorld(pig, Direction.EAST, PULL, HoldRule.axis(Direction.EAST));
        return pig;
    }

    /**
     * A pig held in the world's frame with east as its up, a block and a half off a wall of world blocks: it falls west onto the wall and
     * stands on its face, where the frame has it (the world's coordinates are the frame's), its box lying along the wall's up.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_wall")
    public static void aBodyHeldInTheWorldStandsOnAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_000, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            helper.runAfterDelay(5, () -> {
                Entity pig = pigOffTheWall(space, pos, 1.5);
                Vec3 start = pig.position();
                helper.runAfterDelay(60, () -> {
                    Hold hold = Holds.of(pig);
                    Vec3 at = pig.position();
                    AABB box = pig.getBoundingBox();
                    String facts = String.format(Locale.ROOT, "held %s, standing %s, at %s (began %s), feet %s, box %s", hold != null,
                            hold != null && hold.grounded, at, start, hold == null ? null : hold.feet, box);
                    helper.assertTrue(hold != null && Holds.isWorld(hold.ship) && hold.grounded, "the pig is not standing held in the world's frame: " + facts);
                    helper.assertTrue(Math.abs(at.x - (pos.getX() + 1.0)) < 0.02, "the pig's feet are not on the wall's face: " + facts);
                    helper.assertTrue(Math.abs(at.y - start.y) < 0.02 && Math.abs(at.z - start.z) < 0.02, "the pig slid along the wall: " + facts);
                    helper.assertTrue(at.distanceTo(hold.feet) < 1.0E-9, "the world's frame put the pig somewhere other than its feet: " + facts);
                    helper.assertTrue(Math.abs(box.minX - (pos.getX() + 1.0)) < 0.02 && Math.abs(box.getXsize() - pig.getBbHeight()) < 0.02,
                            "the pig's box does not lie along the wall's up: " + facts);
                    Holds.release(pig);
                    pig.discard();
                    unbuild(space, pos);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A pig standing held on a world wall is saved and loaded again: it is held in the world's frame again at once, at the same feet, with
     * no wait (the world is always here) and no saved hold left on it.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_save")
    public static void aBodyHeldInTheWorldIsHeldAgainWhenItLoads(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_200, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            helper.runAfterDelay(5, () -> {
                Entity pig = pigOffTheWall(space, pos, 0.5);
                helper.runAfterDelay(40, () -> {
                    Hold before = Holds.of(pig);
                    helper.assertTrue(before != null && before.grounded, "the pig was not standing on the wall before it saved");
                    Vec3 feet = before.feet;
                    CompoundTag tag = new CompoundTag();
                    helper.assertTrue(pig.save(tag), "the pig would not save");
                    pig.discard();
                    Entity copy = EntityType.create(tag, space).orElseThrow();
                    ((Mob) copy).goalSelector.removeAllGoals(goal -> true);
                    space.addFreshEntity(copy);
                    helper.runAfterDelay(5, () -> {
                        Hold hold = Holds.of(copy);
                        String facts = String.format(Locale.ROOT, "held %s, feet %s (saved %s), at %s, saved hold left %s", hold != null,
                                hold == null ? null : hold.feet, feet, copy.position(), copy.hasData(ModAttachments.SAVED_HOLD));
                        helper.assertTrue(hold != null && Holds.isWorld(hold.ship) && hold.up == Direction.EAST, "the loaded pig was not held in the world's frame again: " + facts);
                        helper.assertTrue(hold.feet.distanceTo(feet) < 0.02 && copy.position().distanceTo(feet) < 0.02, "the loaded pig is not where it stood: " + facts);
                        helper.assertTrue(hold.grounded, "the loaded pig is not standing: " + facts);
                        helper.assertTrue(!copy.hasData(ModAttachments.SAVED_HOLD), "the pig kept its saved hold once held: " + facts);
                        Holds.release(copy);
                        copy.discard();
                        unbuild(space, pos);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A pig walking along a world wall in the world's frame steps up onto an open trapdoor lying on the wall, three sixteenths of a block
     * proud of it, as it would on a ship: the world's blocks are its frame's own, swept square (and so with a step up), not met a second
     * time as blocks of the world beside a ship.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_world_step")
    public static void aBodyHeldInTheWorldStepsUpAlongAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_400, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            wall(space, pos);
            space.setBlock(pos.offset(1, 0, 1), Blocks.IRON_TRAPDOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.EAST)
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true), 3);
            helper.runAfterDelay(5, () -> {
                Entity pig = pigOffTheWall(space, pos, 0.0);
                pig.setPos(pig.getX(), pig.getY(), pos.getZ() - 1.0);
                Holds.of(pig).feet = pig.position();
                helper.runAfterDelay(10, () -> {
                    Holds.of(pig).walk = new Vec3(0.0, 0.0, 0.1);
                    helper.runAfterDelay(22, () -> {
                        Hold hold = Holds.of(pig);
                        Vec3 at = pig.position();
                        String facts = String.format(Locale.ROOT, "held %s, standing %s, at %s", hold != null, hold != null && hold.grounded, at);
                        helper.assertTrue(hold != null && at.z > pos.getZ() + 1.0 && at.z < pos.getZ() + 2.0, "the pig did not walk onto the trapdoor: " + facts);
                        helper.assertTrue(Math.abs(at.x - (pos.getX() + 1.0 + 3.0 / 16.0)) < 0.02, "the pig is not standing on the trapdoor: " + facts);
                        Holds.release(pig);
                        pig.discard();
                        space.setBlock(pos.offset(1, 0, 1), Blocks.AIR.defaultBlockState(), 3);
                        unbuild(space, pos);
                        helper.succeed();
                    });
                });
            });
        });
    }
}
