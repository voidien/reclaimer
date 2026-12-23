package com.voidreclaimer.gametest.replicator;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.core.CoresGone;
import com.voidreclaimer.debug.LedgerDebug;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.network.NoticePayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.station.AnchorMissed;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug ledger} (t1119e-ledger-debug): the two ledgers that tell a player what happened while they were away, written for a player who is
 * here and read by the real login (a player removed and joined again through the saved player file), which is what the command is for.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LedgerDebugGameTests {
    private LedgerDebugGameTests() {}

    /** Runs {@code void_reclaimer debug ledger<rest>} as {@code player} with a gamemaster's permission; returns the command's result. */
    private static int run(ServerPlayer player, String rest) {
        var source = player.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
        try {
            return player.server.getCommands().getDispatcher().execute("void_reclaimer debug ledger" + rest, source);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("debug ledger" + rest + " did not run: " + e.getMessage());
        }
    }

    /** The key of the body of a toast, which is what tells an Anchor that ran out from one that ran low. */
    private static String body(CustomPacketPayload payload) {
        return payload instanceof NoticePayload notice && notice.body().getContents() instanceof TranslatableContents text ? text.getKey() : String.valueOf(payload);
    }

    /** The owner is logged out, and back in through the saved player file, with what the server sends them as they log in kept in the list returned. */
    private static TestPlayers.Recorder relog(GameTestHelper helper, ServerPlayer[] who) {
        UUID id = who[0].getUUID();
        TestPlayers.remove(who[0]);
        who[0] = null;
        TestPlayers.Recorder told = TestPlayers.record(id, NoticePayload.TYPE);
        who[0] = TestPlayers.joinAs(helper, id);
        TestPlayers.stopRecording(id);
        return told;
    }

    /**
     * {@code anchor_missed} writes four made-up Anchors and tells them now: three toasts one by one (the two that ran out, then a low one) and one
     * for the other; the ledger keeps them until a login, which tells the same again and empties the ledger; {@code clear} takes them back.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugLedgerAnchorMissedTellsAsLoginDoesAndTheRealLoginTellsItAgain(GameTestHelper helper) {
        ServerPlayer[] who = {TestPlayers.survivalInDeepSpace(helper, 226_000.5, 80, 0.5)};
        UUID id = who[0].getUUID();
        var server = who[0].server;
        List<String> expected = List.of("toast.void_reclaimer.station_anchor.empty_away", "toast.void_reclaimer.station_anchor.empty_away",
                "toast.void_reclaimer.station_anchor.losing_away", "toast.void_reclaimer.station_anchor.more_away");
        try {
            helper.assertTrue(run(who[0], "") == 0, "debug ledger found something in the ledgers of a player who had nothing written");
            TestPlayers.Recorder now = TestPlayers.record(who[0], NoticePayload.TYPE);
            helper.assertTrue(run(who[0], " anchor_missed") == LedgerDebug.MADE_UP, "anchor_missed did not say how many Anchors the ledger holds");
            TestPlayers.stopRecording(who[0]);
            helper.assertTrue(now.all(NoticePayload.class).stream().map(LedgerDebugGameTests::body).toList().equals(expected), "anchor_missed did not send what login sends: " + now.all(NoticePayload.class).stream().map(LedgerDebugGameTests::body).toList());
            helper.assertTrue(AnchorMissed.of(server, id).size() == LedgerDebug.MADE_UP, "the ledger does not hold the made-up Anchors: " + AnchorMissed.of(server, id));
            helper.assertTrue(run(who[0], " @s") == LedgerDebug.MADE_UP, "debug ledger does not count the Anchors it holds");

            helper.assertTrue(run(who[0], " anchor_missed @s clear") == LedgerDebug.MADE_UP, "clear did not say how many lines it took back");
            helper.assertTrue(AnchorMissed.of(server, id).isEmpty(), "clear left lines in the ledger: " + AnchorMissed.of(server, id));
            helper.assertTrue(run(who[0], " anchor_missed clear") == 0, "a second clear found lines");

            // The player argument: the lines are written for the player named, not for the one who runs the command.
            ServerPlayer other = TestPlayers.join(helper);
            try {
                String name = other.getScoreboardName();
                helper.assertTrue(run(who[0], " anchor_missed " + name) == LedgerDebug.MADE_UP, "anchor_missed with a player did not write for them");
                helper.assertTrue(AnchorMissed.of(server, other.getUUID()).size() == LedgerDebug.MADE_UP && AnchorMissed.of(server, id).isEmpty(),
                        "anchor_missed with a player wrote for the wrong one: " + AnchorMissed.of(server, other.getUUID()) + " and " + AnchorMissed.of(server, id));
                helper.assertTrue(run(who[0], " anchor_missed " + name + " clear") == LedgerDebug.MADE_UP && AnchorMissed.of(server, other.getUUID()).isEmpty(),
                        "anchor_missed clear with a player did not take their lines back");
            } finally {
                TestPlayers.remove(other);
            }

            // Away, what the world writes for them can be read, here by id (this server keeps no names); only their login empties it.
            AnchorMissed.write(server, other.getUUID(), LedgerDebug.madeUp(other.level().dimension()).get(0));
            List<String> away = TestCommands.run(who[0].createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS), "void_reclaimer debug ledger away " + other.getStringUUID());
            int kept = AnchorMissed.take(server, other.getUUID()).size();
            helper.assertTrue(kept == 1 && away.size() > 2 && away.get(0).contains(", who is away (written") && away.get(2).contains("Debug Anchor A: ran out"),
                    "debug ledger of a player who is away, whose ledger holds " + kept + ": " + away);

            run(who[0], " anchor_missed");
            TestPlayers.Recorder login = relog(helper, who);
            helper.assertTrue(login.all(NoticePayload.class).stream().map(LedgerDebugGameTests::body).toList().equals(expected), "the real login did not tell what the command wrote: " + login.all(NoticePayload.class).stream().map(LedgerDebugGameTests::body).toList());
            helper.assertTrue(AnchorMissed.of(server, id).isEmpty(), "the login left the lines in the ledger: " + AnchorMissed.of(server, id));
            helper.succeed();
        } finally {
            if (who[0] != null) {
                TestPlayers.remove(who[0]);
            }
        }
    }

    /**
     * {@code cores_gone} writes the places of the listed Backup Cores down as gone, tells nothing, and the real login takes them off the list;
     * with nothing written a login keeps the core listed, and {@code clear} takes the places back. A player with no core on the list is refused.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void debugLedgerCoresGoneTakesTheListedCoresOffTheListAtLoginAndTellsNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(227_000, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 6, () -> {
            ServerPlayer[] who = {TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5)};
            UUID id = who[0].getUUID();
            var server = who[0].server;
            try {
                helper.assertTrue(run(who[0], " cores_gone") == 0, "cores_gone wrote a place for a player with no Backup Core");
                helper.assertTrue(CoresGone.of(server, id).isEmpty(), "cores_gone wrote a place for a player with no Backup Core: " + CoresGone.of(server, id));

                BlockPos at = origin.offset(2, 0, 0);
                who[0].setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.BACKUP_CORE.get()));
                helper.assertTrue(Nanites.buildAt(who[0], at, Direction.UP) == Nanites.Result.BUILT, "the Backup Core was not placed");
                GlobalPos place = GlobalPos.of(who[0].serverLevel().dimension(), at);
                helper.assertTrue(BackupCores.list(who[0]).get(place).isPresent(), "the core is not on its owner's list");

                // With nothing written, a login keeps the core: so the next step's loss is the ledger's.
                relog(helper, who);
                helper.assertTrue(BackupCores.list(who[0]).get(place).isPresent(), "a login with nothing written took the core off the list: " + BackupCores.list(who[0]));

                helper.assertTrue(run(who[0], " cores_gone") == 1, "cores_gone did not say how many places it wrote");
                helper.assertTrue(CoresGone.of(server, id).equals(List.of(place)), "cores_gone did not write the core's place: " + CoresGone.of(server, id));
                helper.assertTrue(BackupCores.list(who[0]).get(place).isPresent(), "the list lost the core before any login");
                helper.assertTrue(run(who[0], " @s") == 1, "debug ledger does not count the places it holds");
                helper.assertTrue(run(who[0], " cores_gone @s clear") == 1, "clear did not say how many places it took back");
                helper.assertTrue(CoresGone.of(server, id).isEmpty(), "clear left places in the ledger: " + CoresGone.of(server, id));

                run(who[0], " cores_gone");
                TestPlayers.Recorder told = relog(helper, who);
                BackupCoreList list = BackupCores.list(who[0]);
                helper.assertTrue(list.get(place).isEmpty() && list.waiting().stream().noneMatch(entry -> entry.pos().equals(place)),
                        "the login did not take the written place off the list: " + list);
                helper.assertTrue(CoresGone.of(server, id).isEmpty(), "the login left the place in the ledger: " + CoresGone.of(server, id));
                helper.assertTrue(told.count(NoticePayload.class) == 0, "a gone core is told to the owner, who should only find it off the list: " + told);
                helper.assertTrue(who[0].serverLevel().getBlockState(at).is(ModBlocks.BACKUP_CORE.get()), "the command took the core's block");
                helper.succeed();
            } finally {
                if (who[0] != null) {
                    TestPlayers.remove(who[0]);
                }
            }
        });
    }

    /**
     * {@code crew_away} writes the player's line of the guests' ledger as one logged out aboard a made-up vessel a black hole took, and the
     * readout shows it; at the next login the player is taken as if aboard (dead of the black hole) and the line ends.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugLedgerCrewAwayIsTakenAtTheNextLogin(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 228_000.5, 80, 0.5);
        UUID id = player.getUUID();
        var server = player.server;
        helper.assertTrue(run(player, " crew_away") == 1, "crew_away did not write a line");
        var line = com.voidreclaimer.blackhole.CrewAway.of(server, id);
        helper.assertTrue(line.isPresent() && line.get().vessel().equals(LedgerDebug.MADE_UP_VESSEL) && line.get().lost().isPresent(),
                "crew_away did not write a lost line aboard the made-up vessel: " + line);
        helper.assertTrue(run(player, "") == 1, "the readout does not count the line");
        TestPlayers.remove(player);
        helper.assertTrue(com.voidreclaimer.blackhole.CrewAway.of(server, id).isPresent(), "the logout ended the lost line");
        ServerPlayer back = TestPlayers.joinAs(helper, id, "vr_test_ledger_crew");
        back.hasChangedDimension();
        back.doTick();
        helper.runAfterDelay(3, () -> {
            try {
                net.minecraft.world.damagesource.DamageSource last = back.getLastDamageSource();
                helper.assertTrue(back.isDeadOrDying() && last != null && last.is(com.voidreclaimer.registry.ModDamageTypes.BLACK_HOLE),
                        "the login after crew_away did not take the player: " + (last == null ? "no damage" : last.getMsgId()));
                helper.assertTrue(com.voidreclaimer.blackhole.CrewAway.of(server, id).isEmpty(), "the line outlived the take");
            } finally {
                TestPlayers.remove(back);
                com.voidreclaimer.blackhole.CrewAway.take(server, id);
            }
            helper.succeed();
        });
    }

    /** {@code crew_away clear} takes the line back: the next login takes no one. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugLedgerCrewAwayClearTakesTheLineBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 228_500.5, 80, 0.5);
        UUID id = player.getUUID();
        var server = player.server;
        helper.assertTrue(run(player, " crew_away") == 1, "crew_away did not write a line");
        helper.assertTrue(run(player, " crew_away clear") == 1, "crew_away clear did not take the line back");
        helper.assertTrue(com.voidreclaimer.blackhole.CrewAway.of(server, id).isEmpty(), "the line is still there after clear");
        helper.assertTrue(run(player, " crew_away clear") == 0, "a second clear found a line");
        TestPlayers.remove(player);
        ServerPlayer back = TestPlayers.joinAs(helper, id, "vr_test_ledger_clear");
        back.hasChangedDimension();
        back.doTick();
        helper.runAfterDelay(3, () -> {
            try {
                helper.assertTrue(!back.isDeadOrDying(), "the login after crew_away clear took the player");
            } finally {
                TestPlayers.remove(back);
                com.voidreclaimer.blackhole.CrewAway.take(server, id);
            }
            helper.succeed();
        });
    }
}
