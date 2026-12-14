package com.voidreclaimer.gametest.world;

import com.voidreclaimer.ConfigSync;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.ServerConfigPayload;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The server's main config reaches a player who does not own the world ({@link ConfigSync}): the GameTest server is a dedicated one, so
 * every test player is such a player. Sent as the player logs in, and again when the config reloads, with the values the server runs on.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ConfigSyncGameTests {
    private ConfigSyncGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPlayerIsSentTheServersConfigOnLoginAndAgainOnAReload(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        List<CustomPacketPayload> got = TestPlayers.record(id, ServerConfigPayload.TYPE);
        ServerPlayer player = TestPlayers.joinAs(helper, id);
        String wrong = sentTheLiveValues(got, "on login");
        if (wrong != null) {
            TestPlayers.remove(player);
            helper.fail(wrong);
            return;
        }
        got.clear();
        ConfigSync.reloaded();
        helper.runAfterDelay(2, () -> {
            String again = sentTheLiveValues(got, "after a reload");
            TestPlayers.remove(player);
            if (again != null) {
                helper.fail(again);
            } else {
                helper.succeed();
            }
        });
    }

    /**
     * The HUD Link's switch {@code hud.needsLink} (client/hud/HudGate) rides in the config sent to players, with the value the server runs on,
     * so a player's HUD obeys the server's switch and not its own file's (docs/design/ui.md, "HUD Link").
     */
    @GameTest(template = "empty")
    public static void theHudLinkSwitchIsSentWithTheServersConfig(GameTestHelper helper) {
        byte[] live = ConfigSync.serverBytes();
        if (live == null) {
            helper.fail("the server has no config to send");
            return;
        }
        com.electronwill.nightconfig.core.CommentedConfig sent = com.electronwill.nightconfig.toml.TomlFormat.instance().createParser()
                .parse(new String(live, java.nio.charset.StandardCharsets.UTF_8));
        Object value = sent.get(List.of("hud", "needsLink"));
        if (!(value instanceof Boolean flag) || flag != com.voidreclaimer.Config.HUD_NEEDS_LINK.get()) {
            helper.fail("the config sent to players says hud.needsLink = " + value + ", not the server's "
                    + com.voidreclaimer.Config.HUD_NEEDS_LINK.get());
            return;
        }
        helper.succeed();
    }

    /** Null if exactly one config was sent, holding the values the server runs on; else what was wrong. */
    private static String sentTheLiveValues(List<CustomPacketPayload> got, String when) {
        if (got.size() != 1) {
            return "the player was sent " + got.size() + " server configs " + when + ", not 1";
        }
        byte[] live = ConfigSync.serverBytes();
        if (live == null || !Arrays.equals(((ServerConfigPayload) got.get(0)).toml(), live)) {
            return "the config sent " + when + " is not the values the server runs on (" + (live == null ? "none" : live.length + " bytes")
                    + " live, " + ((ServerConfigPayload) got.get(0)).toml().length + " sent)";
        }
        return null;
    }
}
