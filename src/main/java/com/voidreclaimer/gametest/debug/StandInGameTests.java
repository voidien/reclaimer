package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.debug.StandIns;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug standin}: a stand-in second player beside its caller, wearing its body, trailing its path, and leaving no file behind. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StandInGameTests {
    private StandInGameTests() {}

    private static final BlockPos SPOT = new BlockPos(823000, 100, 0);
    /** How far the caller moves each tick of its walk, along z. */
    private static final double STEP = 0.25;
    private static final int WALK = StandIns.DELAY_TICKS + 20;

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStandInWearsTheBodyTrailsThePathAndLeavesNoFile(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, SPOT, 4, () -> {
            ServerPlayer caller = TestPlayers.survivalInDeepSpace(helper, SPOT.getX() + 0.5, SPOT.getY(), SPOT.getZ() + 0.5);
            TestPlayers.installModule(caller, ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            CommandSourceStack source = caller.createCommandSourceStack().withPermission(2);
            List<String> said = TestCommands.run(source, "void_reclaimer debug standin add");
            ServerPlayer standIn = StandIns.of(caller).orElse(null);
            if (standIn == null) {
                TestPlayers.remove(caller);
                helper.fail("no stand-in after add: " + said);
                return;
            }
            UUID account = standIn.getUUID();
            MinecraftServer server = caller.getServer();
            try {
                helper.assertTrue(said.stream().anyMatch(line -> line.contains("Stand-in")), "the feedback names no stand-in: " + said);
                helper.assertTrue(standIn.getGameProfile().getName().startsWith("standin_"), "named " + standIn.getGameProfile().getName());
                helper.assertTrue(server.getPlayerList().getPlayer(account) == standIn, "the stand-in is not an online player");
                helper.assertTrue(standIn.level() == space, "the stand-in is in " + standIn.level().dimension().location());
                double apart = standIn.position().distanceTo(caller.position());
                helper.assertTrue(Math.abs(apart - StandIns.BESIDE) < 0.01, "the stand-in is " + apart + " blocks off");
                helper.assertTrue(Bodies.data(standIn).equals(Bodies.data(caller)), "the stand-in does not wear the caller's body");
                helper.assertTrue(!Bodies.data(caller).equals(Bodies.starter()), "the caller's body is the starter, so the copy proves nothing");
                // An autosave writes every online player: not the stand-in.
                server.getPlayerList().saveAll();
                helper.assertTrue(files(server, account).isEmpty(), "an autosave wrote " + files(server, account));
                helper.assertTrue(TestCommands.run(source, "void_reclaimer debug standin follow").stream().anyMatch(l -> l.contains("follows")),
                        "follow said no follow");
            } catch (RuntimeException e) {
                StandIns.remove(source, caller);
                TestPlayers.remove(caller);
                throw e;
            }
            Vec3 start = standIn.position();
            walk(helper, caller, standIn, start, 1, () -> {
                List<String> gone = TestCommands.run(source, "void_reclaimer debug standin remove");
                TestPlayers.remove(caller);
                helper.assertTrue(gone.stream().anyMatch(line -> line.contains("removed")), "remove said " + gone);
                helper.assertTrue(server.getPlayerList().getPlayer(account) == null, "the stand-in is still online");
                helper.assertTrue(files(server, account).isEmpty(), "its leaving wrote " + files(server, account));
                helper.succeed();
            });
        });
    }

    /** Moves the caller {@link #STEP} along z each tick, and checks the stand-in stays put, then walks the same path 2 s behind. */
    private static void walk(GameTestHelper helper, ServerPlayer caller, ServerPlayer standIn, Vec3 start, int step, Runnable done) {
        helper.runAfterDelay(1, () -> {
            try {
                if (step == StandIns.DELAY_TICKS / 2) {
                    helper.assertTrue(standIn.position().distanceTo(start) < 1.0e-6, "the stand-in moved before its delay: " + standIn.position());
                }
                if (step > StandIns.DELAY_TICKS + 5) {
                    Vec3 at = caller.position();
                    Vec3 trail = standIn.position();
                    double behind = at.z - trail.z;
                    helper.assertTrue(Math.abs(trail.x - at.x) < 1.0e-6, "the stand-in is not on the caller's path: x " + trail.x + " vs " + at.x);
                    helper.assertTrue(Math.abs(behind - StandIns.DELAY_TICKS * STEP) <= 2 * STEP,
                            "the stand-in is " + behind + " blocks behind, not " + StandIns.DELAY_TICKS * STEP);
                }
            } catch (RuntimeException e) {
                StandIns.remove(caller.createCommandSourceStack(), caller);
                TestPlayers.remove(caller);
                throw e;
            }
            if (step >= WALK) {
                done.run();
                return;
            }
            caller.moveTo(caller.getX(), caller.getY(), caller.getZ() + STEP, caller.getYRot(), caller.getXRot());
            walk(helper, caller, standIn, start, step + 1, done);
        });
    }

    /** The stand-in's files on the disk: its player file (and its old copy), stats and advancements. */
    private static List<Path> files(MinecraftServer server, UUID account) {
        return List.of(
                server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(account + ".dat"),
                server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(account + ".dat_old"),
                server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(account + ".json"),
                server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve(account + ".json"))
                .stream().filter(Files::exists).toList();
    }
}
