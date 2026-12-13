package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.core.AwayLedger;
import com.voidreclaimer.core.CoresGone;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.SeatsAway;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The one away ledger (core/AwayLedger, n1212c-idea-away-ledgers-one-file): a world saved before it kept its away lines in three attachments
 * of their own; every line there is moved into the ledger and still acts at that player's login, and the old attachments are removed.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AwayLedgerGameTests {
    private AwayLedgerGameTests() {}

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theOldAwayAttachmentsMoveIntoTheOneLedgerAndStillActAtLogin(GameTestHelper helper) {
        String name = "vr_test_away_ledger";
        UUID back = id(name);
        UUID away = id(name + "_away");
        UUID vessel = id(name + "_vessel");
        UUID seat = id(name + "_seat");
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = server.overworld();
        GlobalPos core = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
        CrewAway.Aboard aboard = CrewAway.Aboard.at(ModDimensions.DEEP_SPACE, vessel, Optional.of("Old save"), 10L);
        SeatsAway.Line linked = new SeatsAway.Line(seat, Optional.empty(), 0L);

        // As a world saved before the one ledger reads: each kind of line in an attachment of its own.
        overworld.setData(ModAttachments.CORES_GONE, CoresGone.EMPTY.plus(back, core).plus(away, core));
        overworld.setData(ModAttachments.CREW_AWAY, CrewAway.EMPTY.with(back, aboard).with(away, aboard));
        overworld.setData(ModAttachments.SEATS_AWAY, SeatsAway.EMPTY.with(back, linked).with(away, linked));

        AwayLedger ledger = AwayLedger.of(server);
        helper.assertTrue(ledger.cores().of(back).equals(List.of(core)) && ledger.cores().of(away).equals(List.of(core)),
                "the gone cores did not all arrive in the ledger: " + ledger.cores());
        helper.assertTrue(ledger.crew().of(back).equals(Optional.of(aboard)) && ledger.crew().of(away).equals(Optional.of(aboard)),
                "the crew lines did not all arrive in the ledger: " + ledger.crew());
        helper.assertTrue(ledger.seats().of(back).equals(Optional.of(linked)) && ledger.seats().of(away).equals(Optional.of(linked)),
                "the seat lines did not all arrive in the ledger: " + ledger.seats());
        helper.assertFalse(overworld.hasData(ModAttachments.CORES_GONE) || overworld.hasData(ModAttachments.CREW_AWAY)
                || overworld.hasData(ModAttachments.SEATS_AWAY), "an old attachment was left after the move");

        ServerPlayer player = TestPlayers.joinAs(helper, back, name);
        List<GlobalPos> coresAfter = CoresGone.of(server, back);
        Optional<SeatsAway.Line> seatAfter = SeatsAway.of(server, back);
        boolean armed = CrewAway.armed(back);
        TestPlayers.remove(player);
        CrewAway.take(server, back);
        CoresGone.take(server, away);
        CrewAway.take(server, away);
        AwayLedger.setSeats(server, AwayLedger.seats(server).without(away).without(back));

        helper.assertTrue(coresAfter.isEmpty(), "the login did not take the gone cores off the ledger: " + coresAfter);
        helper.assertTrue(seatAfter.isEmpty(), "the login did not end the seat line: " + seatAfter);
        helper.assertTrue(armed, "the login did not arm the player whose vessel is not here, as a crew line does");
        helper.succeed();
    }
}
