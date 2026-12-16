package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.marks.Waypoints;
import com.voidreclaimer.network.WaypointPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.ship.jump.JumpMarks;
import com.voidreclaimer.ship.jump.JumpPlaces;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;

/**
 * A player's waypoints ({@code marks/PlayerWaypoints}, the {@code gps-marks} PR): the one list, the Jump Drive's marks in it, changed only
 * through the server's checks, saved and sent to the player alone.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WaypointGameTests {
    private WaypointGameTests() {}

    private static String key(Component said) {
        return said.getContents() instanceof TranslatableContents words ? words.getKey() : said.getString();
    }

    private static WaypointPayload ask(WaypointPayload.Action action, String name, String text, Optional<Vec3> point, int colour, boolean shown) {
        return new WaypointPayload(action, name, text, point, colour, shown);
    }

    private static String edit(ServerPlayer player, WaypointPayload.Action action, String name, String text, Optional<Vec3> point, int colour, boolean shown) {
        return key(PlayerWaypoints.edit(player, ask(action, name, text, point, colour, shown)));
    }

    /** The waypoints a player is told of last, from the attachment syncs recorded, or null when none was sent. */
    private static Waypoints lastSent(ServerPlayer player, TestPlayers.Recorder got) {
        List<SyncAttachmentsPayload> syncs = got.all(SyncAttachmentsPayload.class);
        for (int i = syncs.size() - 1; i >= 0; i--) {
            SyncAttachmentsPayload sync = syncs.get(i);
            if (sync.types().equals(List.of(ModAttachments.HUD_MARKS.get()))) {
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(sync.syncPayload()), player.registryAccess());
                return buf.readBoolean() ? HudMarks.STREAM_CODEC.decode(buf).waypoints() : null;
            }
        }
        return null;
    }

    /**
     * Each change the payload asks is made, or refused with its reason and nothing changed: an add here at the player's spot and an add at a
     * point near, but not one past the view distance or not finite; a rename onto a name taken; a recolour, a show and a remove; and at
     * {@code jump.mostMarks} the next new one, said in words that name the most. The list reaches the owner's client. A spectator's change
     * is dropped.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void eachWaypointChangeIsCheckedAndTheCapRefusesTheNext(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 655_100.5, 120, 0.5);
        try {
            TestPlayers.Recorder got = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
            helper.assertTrue(WaypointPayload.receive(player, ask(WaypointPayload.Action.ADD_HERE, " Home§a ", "", Optional.empty(), 0xFF0000, true)),
                    "the first change was dropped");
            Waypoint home = PlayerWaypoints.of(player).named("home").orElseThrow(() -> new IllegalStateException("no waypoint Home"));
            helper.assertTrue(home.name().equals("Home") && home.at().distanceTo(player.position()) < 1e-6 && home.colour() == 0xFF0000 && home.shown()
                    && home.dimension().equals(player.level().dimension()) && home.source().equals(Waypoint.PLAYER), "the waypoint made here is " + home);
            Waypoints sent = lastSent(player, got);
            TestPlayers.stopRecording(player);
            helper.assertTrue(sent != null && sent.list().equals(List.of(home)), "the owner was sent " + sent);

            Vec3 near = player.getEyePosition().add(0, 0, 40);
            Vec3 far = player.getEyePosition().add(0, 0, PlayerWaypoints.reach(player) + 1);
            helper.assertTrue(edit(player, WaypointPayload.Action.ADD_AT, "Rock", "", Optional.of(near), 0x00FF00, false).endsWith(".added")
                    && PlayerWaypoints.of(player).named("Rock").orElseThrow().at().equals(near), "a waypoint at a point near was not made there");
            helper.assertTrue(edit(player, WaypointPayload.Action.ADD_AT, "Far", "", Optional.of(far), 0, true).endsWith(".too_far")
                    && edit(player, WaypointPayload.Action.ADD_AT, "Odd", "", Optional.of(new Vec3(Double.NaN, 0, 0)), 0, true).endsWith(".too_far")
                    && edit(player, WaypointPayload.Action.ADD_AT, "None", "", Optional.empty(), 0, true).endsWith(".too_far")
                    && PlayerWaypoints.of(player).size() == 2, "a point too far, not finite or missing was taken: " + PlayerWaypoints.of(player));

            helper.assertTrue(edit(player, WaypointPayload.Action.RENAME, "rock", "HOME", Optional.empty(), 0, false).endsWith(".name_taken")
                    && edit(player, WaypointPayload.Action.RENAME, "rock", "Ice", Optional.empty(), 0, false).endsWith(".renamed")
                    && PlayerWaypoints.of(player).named("Ice").isPresent() && PlayerWaypoints.of(player).named("Rock").isEmpty(), "a rename went wrong");
            helper.assertTrue(edit(player, WaypointPayload.Action.RECOLOUR, "ice", "", Optional.empty(), 0x123456, false).endsWith(".recoloured")
                    && edit(player, WaypointPayload.Action.SHOW, "ice", "", Optional.empty(), 0, true).endsWith(".shown")
                    && PlayerWaypoints.of(player).named("Ice").orElseThrow().colour() == 0x123456 && PlayerWaypoints.of(player).named("Ice").orElseThrow().shown(),
                    "a recolour or a show did not change the waypoint: " + PlayerWaypoints.of(player));
            helper.assertTrue(edit(player, WaypointPayload.Action.REMOVE, "Nowhere", "", Optional.empty(), 0, false).endsWith(".none_named")
                    && edit(player, WaypointPayload.Action.REMOVE, "ICE", "", Optional.empty(), 0, false).endsWith(".removed")
                    && PlayerWaypoints.of(player).size() == 1, "a remove went wrong: " + PlayerWaypoints.of(player));

            int most = Config.JUMP_MOST_MARKS.get();
            for (int i = PlayerWaypoints.of(player).size(); i < most; i++) {
                helper.assertTrue(edit(player, WaypointPayload.Action.ADD_HERE, "W" + i, "", Optional.empty(), 0, false).endsWith(".added"),
                        "waypoint " + i + " of " + most + " was refused");
            }
            Component full = PlayerWaypoints.edit(player, ask(WaypointPayload.Action.ADD_HERE, "One more", "", Optional.empty(), 0, false));
            helper.assertTrue(key(full).equals("message.void_reclaimer.waypoint.full") && full.getString().contains(Integer.toString(most))
                    && PlayerWaypoints.of(player).size() == most && PlayerWaypoints.of(player).named("One more").isEmpty(),
                    "the waypoint past the most was not refused, or the refusal did not name the most: " + full.getString());
            helper.assertTrue(edit(player, WaypointPayload.Action.ADD_HERE, "home", "", Optional.empty(), 0x0000FF, false).endsWith(".added")
                    && PlayerWaypoints.of(player).size() == most && PlayerWaypoints.of(player).named("Home").orElseThrow().colour() == 0x0000FF,
                    "a name again did not move its waypoint at the full list");

            player.setGameMode(GameType.SPECTATOR);
            helper.assertTrue(!WaypointPayload.receive(player, ask(WaypointPayload.Action.REMOVE, "Home", "", Optional.empty(), 0, false))
                    && PlayerWaypoints.of(player).named("Home").isPresent(), "a spectator's change was taken");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * "Mark here" from the jump list makes a waypoint, hidden on the HUD as the marks always were, which the list and the HUD's list both
     * hold; a forget from the list takes the waypoint off.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMarkFromTheJumpListIsAWaypoint(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 655_300.5, 120, 0.5);
        try {
            JumpList.mark(player, "Spot", false, null);
            Waypoint spot = player.getData(ModAttachments.HUD_MARKS).waypoints().named("spot")
                    .orElseThrow(() -> new IllegalStateException("the mark from the list is not a waypoint: " + player.getData(ModAttachments.HUD_MARKS)));
            helper.assertTrue(spot.at().equals(JumpMarks.here(player)) && !spot.shown() && spot.colour() == Waypoint.DEFAULT_COLOUR,
                    "the mark's waypoint is " + spot);
            helper.assertTrue(JumpList.placesOf(player).stream().anyMatch(place -> place.name().equals("Spot") && place.kind().equals(JumpList.MARK)),
                    "the jump list does not show the waypoint as a mark");
            PlayerWaypoints.show(player, "Spot", true);
            JumpList.mark(player, "spot", false, null);
            helper.assertTrue(PlayerWaypoints.of(player).named("Spot").orElseThrow().shown() && PlayerWaypoints.of(player).size() == 1,
                    "marking a name again lost the waypoint's HUD switch, or made a second one");
            JumpList.mark(player, "SPOT", true, null);
            helper.assertTrue(PlayerWaypoints.of(player).size() == 0, "the forget from the list left the waypoint");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A save from before the one list: the Jump Drive's marks join the waypoints as the player logs in, every one with its name and point,
     * a name the waypoints have already numbered and a mark that can't be read kept as saved; a jump list reads them as marks; logging in
     * again joins nothing twice; a death keeps them, and the known jump places beside them.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void oldJumpMarksJoinTheWaypointsAtLoginOnce(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 655_500.5, 120, 0.5);
        var space = player.level().dimension();
        Waypoint had = Waypoint.mark("Home", space, new Vec3(1, 2, 3));
        player.setData(ModAttachments.HUD_MARKS, HudMarks.NONE.withWaypoints(new Waypoints(List.of(had), List.of())));
        CompoundTag broken = new CompoundTag();
        broken.put("name", StringTag.valueOf("Broken"));
        JumpPlaces.Known relay = new JumpPlaces.Known(VoidReclaimer.id("relay"), new java.util.UUID(0x655L, 0x500L), space, "", new Vec3(7, 8, 9));
        player.setData(ModAttachments.JUMP_PLACES, new JumpPlaces(List.of(relay),
                List.of(Waypoint.mark("Far", space, new Vec3(9_000, 5, -7)), Waypoint.mark("home", space, new Vec3(4, 5, 6))), List.of(broken)));
        ServerPlayer back = TestPlayers.rejoin(helper, player);
        ServerPlayer respawned = null;
        try {
            Waypoints joined = back.getData(ModAttachments.HUD_MARKS).waypoints();
            helper.assertTrue(joined.list().stream().map(Waypoint::name).toList().equals(List.of("Home", "Far", "home (2)")),
                    "the login did not join the old marks as they were: " + joined);
            helper.assertTrue(joined.named("Far").orElseThrow().at().equals(new Vec3(9_000, 5, -7))
                    && joined.named("home (2)").orElseThrow().at().equals(new Vec3(4, 5, 6)), "a joined mark lost its point: " + joined);
            helper.assertTrue(joined.unread().size() == 1, "the mark that can't be read was not kept: " + joined.unread());
            helper.assertTrue(!back.getData(ModAttachments.JUMP_PLACES).hasOldMarks(), "the old marks are still there to join again");
            helper.assertTrue(JumpList.placesOf(back).stream().filter(place -> place.kind().equals(JumpList.MARK)).count() == 3,
                    "the jump list does not show the three joined marks");

            ServerPlayer again = TestPlayers.rejoin(helper, back);
            back = again;
            helper.assertTrue(again.getData(ModAttachments.HUD_MARKS).waypoints().equals(joined), "a second login changed the waypoints: "
                    + again.getData(ModAttachments.HUD_MARKS).waypoints());
            TestPlayers.endSpawnProtection(again);
            again.hurt(again.serverLevel().damageSources().genericKill(), Float.MAX_VALUE);
            respawned = again.server.getPlayerList().respawn(again, false, Entity.RemovalReason.KILLED);
            helper.assertTrue(PlayerWaypoints.of(respawned).equals(joined), "a death left " + PlayerWaypoints.of(respawned) + " of " + joined);
            helper.assertTrue(respawned.getData(ModAttachments.JUMP_PLACES).known().equals(List.of(relay)),
                    "a death left the known places " + respawned.getData(ModAttachments.JUMP_PLACES).known() + ", not the relay");
            helper.succeed();
        } finally {
            TestPlayers.remove(respawned != null ? respawned : back);
        }
    }

    /**
     * An add here aboard a vessel marks the vessel's middle wherever the body stands on it, never refused as too far: a body held 70 blocks
     * from its deck's middle stands in for one at the end of a long vessel. An add at the same point named by the client is refused.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddHereAboardIsTheVesselsMiddleHoweverFarTheBodyStands(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel space = TestPlayers.deepSpace(helper);
        net.minecraft.core.BlockPos spot = new net.minecraft.core.BlockPos(655_700, 120, 0);
        com.voidreclaimer.gametest.TestAreas.inEntityTickingArea(helper, space, spot, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, spot.getX() + 0.5, spot.getY() + 2, spot.getZ() + 0.5);
            com.voidreclaimer.gametest.HeldDecks.Deck deck = com.voidreclaimer.gametest.HeldDecks.build(space, spot, 1, new org.joml.Quaterniond(), (level, top) -> {});
            try {
                com.voidreclaimer.gametest.HeldDecks.heldAt(space, deck, player, deck.top().add(0, 70, 0));
                org.joml.Vector3dc middle = deck.ship().logicalPose().position();
                Vec3 vessel = new Vec3(middle.x(), middle.y(), middle.z());
                helper.assertTrue(player.getEyePosition().distanceTo(vessel) > PlayerWaypoints.reach(player),
                        "the body stands only " + player.getEyePosition().distanceTo(vessel) + " from the vessel's middle, inside the reach");
                String said = edit(player, WaypointPayload.Action.ADD_HERE, "Long deck", "", Optional.empty(), 0, true);
                helper.assertTrue(said.endsWith(".added"), "an add here far from the vessel's middle said " + said);
                Waypoint made = PlayerWaypoints.of(player).named("Long deck").orElseThrow();
                helper.assertTrue(made.at().distanceTo(vessel) < 1e-6, "the add here marked " + made.at() + ", not the vessel's middle " + vessel);
                helper.assertTrue(edit(player, WaypointPayload.Action.ADD_AT, "Named", "", Optional.of(vessel), 0, true).endsWith(".too_far"),
                        "an add at the same point, named by the client, was not held to the reach");
                helper.succeed();
            } finally {
                com.voidreclaimer.space.hold.Holds.release(player);
                deck.remove(space);
                TestPlayers.remove(player);
            }
        });
    }
}
