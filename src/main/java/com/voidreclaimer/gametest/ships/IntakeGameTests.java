package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.world.DustGameTests;
import com.voidreclaimer.hull.IntakeBlock;
import com.voidreclaimer.hull.IntakeBlockEntity;
import com.voidreclaimer.hull.IntakeScoop;
import com.voidreclaimer.hull.StrappedTankBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** An Intake flown through a dust cloud fills the tank it lies on (the owner's answer of 2026-12-25), mouth first and not otherwise. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class IntakeGameTests {
    private static final int FLOWN = 70;

    private IntakeGameTests() {}

    private static BlockState intake(Direction mouth) {
        return IntakeBlock.looking(ModBlocks.INTAKE.get().defaultBlockState(), Direction.UP, mouth);
    }

    private static <T> T find(GameTestHelper helper, ServerLevel level, HeldDecks.Deck deck, Class<T> type, double x, double above) {
        Vec3 want = deck.local(x, above + 0.5, 0);
        BlockPos at = BlockPos.containing(want);
        helper.assertTrue(type.isInstance(level.getBlockEntity(at)), "at " + x + " aboard there is " + level.getBlockState(at));
        return type.cast(level.getBlockEntity(at));
    }

    /**
     * A turned ship flies north of its own through a cloud with four Intakes, each on a tank: the one on a Dust Tank and the one on a fluid tank
     * put in the cloud's kind, as much as the way, the density and the config say; one that looks back and one on a full tank put in nothing.
     * A fifth lies on a Docking Clamp, which is a way in and no tank, and fills the Dust Tank beside it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "intake")
    public static void anIntakeFlownMouthFirstFillsItsTank(GameTestHelper helper) {
        DustCloud cloud = DustGameTests.findCloud(DustGameTests.field(helper));
        BlockPos pos = BlockPos.containing(cloud.center());
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HeldDecks.Deck deck = HeldDecks.build(level, pos, 3, new Quaterniond().rotateY(Math.PI / 2), (space, above) -> {
                for (int x = -3; x <= 3; x += 2) {
                    BlockPos tank = above.offset(x, 0, 0);
                    space.setBlock(tank, (x == 1 ? ModBlocks.STRAPPED_FUEL_TANK : ModBlocks.DUST_TANK).get().defaultBlockState(), 3);
                    space.setBlock(tank.above(), intake(x == -3 ? Direction.SOUTH : Direction.NORTH), 3);
                }
                space.setBlock(above.offset(-2, 0, 2), ModBlocks.DOCKING_CLAMP.get().defaultBlockState(), 3);
                space.setBlock(above.offset(-1, 1, 2), ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
                space.setBlock(above.offset(-2, 1, 2), intake(Direction.NORTH), 3);
            });
            DustField field = DustField.of(level);
            DustTankBlockEntity back = find(helper, level, deck, DustTankBlockEntity.class, -3, 0), dust = find(helper, level, deck, DustTankBlockEntity.class, -1, 0),
                    full = find(helper, level, deck, DustTankBlockEntity.class, 3, 0);
            StrappedTankBlockEntity fluid = find(helper, level, deck, StrappedTankBlockEntity.class, 1, 0);
            IntakeBlockEntity scoop = find(helper, level, deck, IntakeBlockEntity.class, -1, 1), stuck = find(helper, level, deck, IntakeBlockEntity.class, 3, 1),
                    behind = find(helper, level, deck, IntakeBlockEntity.class, -3, 1);
            full.dustSource().give(Map.of(cloud.kind(), DustTankBlockEntity.capacity()), false);
            PlotTicks.whenAboardTicks(helper, deck::ship, 2, () -> {
                Vec3 ahead = deck.world(deck.local(0, 0, -1)).subtract(deck.world(deck.local(0, 0, 0)));
                RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(ahead.x, ahead.y, ahead.z).mul(10), new Vector3d());
                // What was to be scooped by each tick, by the ship's own way.
                double[] sum = new double[FLOWN + 1];
                follow(helper, level, field, scoop.getBlockPos(), Ships.worldCentre(level, scoop.getBlockPos()), sum, 1, () -> {
                try {
                    // Up to 20 ticks pass before its first look and after its last.
                    double most = sum[FLOWN] * 1.05, least = sum[FLOWN - 41] * 0.8;
                    float put = dust.held().get(cloud.kind());
                    helper.assertTrue(least > 0.05 && put >= least && put <= most, "the Dust Tank got " + put + ", not " + least + " to " + most);
                    float beside = ((DustTankBlockEntity) level.getBlockEntity(BlockPos.containing(deck.local(-1, 1.5, 2)))).held().get(cloud.kind());
                    helper.assertTrue(beside > put / 2, "the Dust Tank beside a clamp got " + beside + ", where one under an Intake got " + put);
                    helper.assertTrue(dust.held().total() == put, "another kind went in: " + dust.held());
                    var held = fluid.row();
                    float poured = DustFluid.dust(held.total());
                    helper.assertTrue(DustFluid.kindOf(held.fluid()).filter(cloud.kind()::equals).isPresent() && poured >= least - 0.02 && poured <= most,
                            "the fluid tank got " + poured + " of " + held.fluid() + ", not " + least + " to " + most);
                    helper.assertTrue(back.held().total() == 0f && behind.status().equals(IntakeBlockEntity.STILL), "one that looks back put in " + back.held().total() + ", " + behind.status());
                    helper.assertTrue(scoop.status().equals(IntakeBlockEntity.SCOOPING) && scoop.rate() > 0f && cloud.kind().equals(scoop.kind()),
                            "it says " + scoop.status() + ", " + scoop.rate() + " of " + scoop.kind());
                    helper.assertTrue(stuck.status().equals(IntakeBlockEntity.FULL) && stuck.rate() == 0f, "on a full tank it says " + stuck.status() + " at " + stuck.rate());
                } finally {
                    deck.remove(level);
                }
                helper.succeed();
                });
            });
        });
    }

    /** Adds up, tick by tick, what an Intake at {@code pos} aboard was to scoop, and runs {@code then} after {@link #FLOWN} ticks. */
    private static void follow(GameTestHelper helper, ServerLevel level, DustField field, BlockPos pos, Vec3 last, double[] sum, int tick, Runnable then) {
        helper.runAfterDelay(1, () -> {
            Vec3 at = Ships.worldCentre(level, pos);
            sum[tick] = sum[tick - 1] + at.distanceTo(last) * field.sample(at).density() * Config.INTAKE_SCOOP.get();
            if (tick == FLOWN) {
                then.run();
            } else {
                follow(helper, level, field, pos, at, sum, tick + 1, then);
            }
        });
    }

    /** Standing in a cloud it scoops nothing, and says what it lacks: a way, a tank, or an open mouth. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "intake")
    public static void anIntakeSaysWhatItLacks(GameTestHelper helper) {
        BlockPos pos = BlockPos.containing(DustGameTests.findCloud(DustGameTests.field(helper)).center()).above(24);
        TestAreas.inLoadedArea(helper, pos, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            String[] says = {IntakeBlockEntity.STILL, IntakeBlockEntity.NO_TANK, IntakeBlockEntity.COVERED};
            for (int i = 0; i < says.length; i++) {
                BlockPos at = pos.east(3 * i - 3);
                if (i != 1) {
                    level.setBlock(at.below(), ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
                }
                if (i == 2) {
                    level.setBlock(at.north(), Blocks.STONE.defaultBlockState(), 3);
                }
                level.setBlock(at, intake(Direction.NORTH), 3);
            }
            helper.runAfterDelay(45, () -> {
                for (int i = 0; i < says.length; i++) {
                    BlockPos at = pos.east(3 * i - 3);
                    String status = ((IntakeBlockEntity) level.getBlockEntity(at)).status();
                    helper.assertTrue(status.equals(says[i]), "it says " + status + ", not " + says[i]);
                    helper.assertTrue(i == 1 || ((DustTankBlockEntity) level.getBlockEntity(at.below())).held().total() == 0f, "standing still it scooped");
                }
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -1, -1), pos.offset(3, 0, 0))) {
                    level.removeBlock(at, false);
                }
                helper.succeed();
            });
        });
    }

    /** Less than a millibucket at a time still adds up in a fluid tank, and one that holds something else takes nothing of it. */
    @GameTest(template = "empty")
    public static void aLittleDustAtATimeStillFillsAFluidTank(GameTestHelper helper) {
        float least = DustFluid.dust(1);
        FluidTank tank = new FluidTank(1000);
        float in = 0f;
        float crumb = 0f;
        for (int time = 1; time <= 10; time++) {
            IntakeScoop.Put put = IntakeScoop.fill(tank, DustKinds.METALLIC, least * 0.4f, crumb);
            in += put.in();
            crumb = put.crumb();
            float held = DustFluid.dust(tank.getFluidAmount()) + crumb;
            helper.assertTrue(Math.abs(held - in) < least / 100 && crumb < least * 1.01f, "after " + time + " times " + in + " dust went in, and the tank and the crumb have " + held);
        }
        helper.assertTrue(tank.getFluidAmount() >= 3 && Math.abs(in - least * 4) < least / 100, "of 4 millibuckets the tank has " + tank.getFluidAmount() + " and " + in + " dust went in");
        FluidTank water = new FluidTank(1000);
        water.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE);
        IntakeScoop.Put refused = IntakeScoop.fill(water, DustKinds.METALLIC, least * 0.4f, 0f);
        helper.assertTrue(refused.in() == 0f && refused.crumb() == 0f, "a tank of water took " + refused);
        helper.succeed();
    }
}
