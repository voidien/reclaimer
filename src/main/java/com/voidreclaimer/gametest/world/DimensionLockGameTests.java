package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The lock on the vanilla dimensions as a command meets it ({@code space/DimensionLock}, {@code mixin/TeleportCommandLockMixin}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DimensionLockGameTests {
    private static final String LOCKED = "message.void_reclaimer.dimension_locked";
    private static final String TELEPORTED = "commands.teleport.success.";

    private DimensionLockGameTests() {}

    /**
     * A survival player's {@code /tp} into the Overworld fails with the lock's line, and says nothing of having teleported, and the player
     * stays where it was; its {@code /tp} within deep space still moves it and says so; a creative player's goes through, as the lock lets
     * it. Before the fix the first said "Teleported ..." and left the player in deep space (a known issue since 2026-11-19).
     */
    @GameTest(template = "empty")
    public static void aTeleportIntoALockedDimensionFailsWithTheLocksLine(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 733_100.5, 80.0, 0.5);
        try {
            Vec3 start = player.position();
            List<String> told = run(player, "execute in minecraft:overworld run tp @s 0 120 0");
            helper.assertTrue(told.contains(LOCKED), "a locked /tp did not fail with the lock's line: " + told);
            helper.assertTrue(told.stream().noneMatch(key -> key.startsWith(TELEPORTED)), "a locked /tp still said it teleported: " + told);
            helper.assertTrue(player.level() == space && player.position().distanceTo(start) < 1.0E-6,
                    "a locked /tp moved the player: " + player.level().dimension().location() + " " + player.position());

            told = run(player, "tp @s 733100.5 84 0.5");
            helper.assertTrue(told.contains(TELEPORTED + "location.single") && !told.contains(LOCKED), "a /tp within deep space was refused: " + told);
            helper.assertTrue(player.level() == space && Math.abs(player.getY() - 84.0) < 1.0E-6, "a /tp within deep space did not move the player: "
                    + player.position());

            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            told = run(player, "execute in minecraft:overworld run tp @s 0 120 0");
            helper.assertTrue(told.contains(TELEPORTED + "location.single") && !told.contains(LOCKED), "a creative player's /tp was refused: " + told);
            helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "a creative player's /tp did not reach the Overworld: "
                    + player.level().dimension().location());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Runs a command as the player, as a game master, and gives the lang keys of every line it sent back, success and failure. */
    private static List<String> run(ServerPlayer player, String command) {
        List<String> keys = new ArrayList<>();
        TestCommands.heard(player.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS), command).forEach(line -> keys(line, keys));
        return keys;
    }

    private static void keys(Component line, List<String> out) {
        if (line.getContents() instanceof TranslatableContents translatable) {
            out.add(translatable.getKey());
            for (Object arg : translatable.getArgs()) {
                if (arg instanceof Component inner) {
                    keys(inner, out);
                }
            }
        }
        line.getSiblings().forEach(sibling -> keys(sibling, out));
    }

    /**
     * A body an orbit catch-up carried keeps the vessel's frame (rejoin-dampener-frame); a dimension change ends it, so the server does not
     * go on coasting at the hull's speed in the new world, where the client has no frame (a minor finding of that change's review).
     */
    @GameTest(template = "empty")
    public static void aDimensionChangeEndsACarriedFrame(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 734_100.5, 80.0, 0.5);
        try {
            java.util.UUID vessel = java.util.UUID.randomUUID();
            com.voidreclaimer.flight.ShipFrame.carried(player, vessel, new Vec3(0.5, 0.0, 0.0));
            helper.assertTrue(vessel.equals(com.voidreclaimer.flight.ShipFrame.carried(player)), "the carry did not take");
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            player.teleportTo(player.server.overworld(), 0.5, 120.0, 0.5, 0.0F, 0.0F);
            helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "the player did not reach the Overworld");
            com.voidreclaimer.flight.ShipFrame.tick(player);
            helper.assertTrue(com.voidreclaimer.flight.ShipFrame.carried(player) == null, "the carried frame outlived the dimension change");
            helper.assertTrue(com.voidreclaimer.flight.ShipFrame.speed(player).lengthSqr() == 0.0,
                    "the server still coasts at " + com.voidreclaimer.flight.ShipFrame.speed(player) + " in the new dimension");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
