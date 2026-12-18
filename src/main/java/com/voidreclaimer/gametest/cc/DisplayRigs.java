package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArMirror;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ProgramAr;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.marks.display.DisplayReadout;
import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.network.DisplayScenePayload;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The set-up the display GameTests share ({@code ar-debug}; docs/design/ui.md, "Display scene API"): in one call, a survival player in deep
 * space over a spot whose core carries a HUD Link (Mk II for the world display), with every {@link DisplayScenePayload} it is sent recorded;
 * and the check that the client's copy of a computer's world scene, rebuilt from what was sent as the client builds it ({@link ArMirror}),
 * is the server's own, printing both as {@code /vrclient ar} does ({@link DisplayReadout}) when they differ. Call it inside
 * {@code TestAreas.inLoadedArea}; {@link Rig#end} stops the recording and removes the player.
 */
public final class DisplayRigs {
    private DisplayRigs() {}

    /** A player, its level and what it is sent. */
    public record Rig(ServerLevel level, ServerPlayer player, TestPlayers.Recorder sent) {
        /** The display changes the server sent, in order. */
        public List<DisplayChange> changes() {
            return sent.all(DisplayScenePayload.class).stream().map(DisplayScenePayload::change).toList();
        }

        /** What the client holds of the world display after every change sent so far, built as the client builds it. */
        public ArMirror client() {
            ArMirror mirror = new ArMirror(Displays.WORLD_ID);
            changes().forEach(mirror::apply);
            return mirror;
        }

        /** Fails the test unless the client's copy of {@code computer}'s world layers is the server's scene, layer for layer. */
        public void assertClientHolds(GameTestHelper helper, int computer) {
            Map<String, ArGroup> client = client().groups(computer);
            ArScene scene = ProgramAr.scene(player.getUUID(), computer);
            Map<String, ArGroup> server = scene == null ? Map.of() : scene.groups();
            if (!client.equals(server)) {
                helper.fail("the client's copy of computer #" + computer + " is not the server's scene\nclient:\n" + readout(computer, client)
                        + "\nserver:\n" + readout(computer, server));
            }
        }

        /** Stops the recording and removes the player. */
        public void end() {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    /** A rig whose player's core carries a HUD Link Mk II: it reaches the world display. */
    public static Rig mk2(GameTestHelper helper, BlockPos at) {
        return rig(helper, at, new ItemStack(ModItems.HUD_LINK_MK2.get()));
    }

    /** A rig whose player's core carries {@code link}. */
    public static Rig rig(GameTestHelper helper, BlockPos at, ItemStack link) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer player = carrying(helper, at, link);
        return new Rig(level, player, TestPlayers.record(player, DisplayScenePayload.TYPE));
    }

    /** A survival player in deep space 4 blocks over {@code at} whose core carries {@code link}. */
    public static ServerPlayer carrying(GameTestHelper helper, BlockPos at, ItemStack link) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 4, at.getZ() + 0.5);
        helper.assertTrue(HudLinks.fit(player, link) == HudLinks.Fit.OK, "the test player's core took no Link");
        return player;
    }

    private static String readout(int computer, Map<String, ArGroup> groups) {
        return String.join("\n", DisplayReadout.world(groups.isEmpty() ? Map.of() : Map.of(computer, groups), Map.of(), 0, ArLimits.current(), true));
    }
}
