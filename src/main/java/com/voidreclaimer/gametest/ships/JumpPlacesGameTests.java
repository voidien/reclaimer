package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.jump.JumpMarks;
import com.voidreclaimer.ship.jump.JumpPlaces;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3dc;

/** The jump drive's places (jump drive PR 2b): a player's marks, saved on the player and kept on death. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpPlacesGameTests {
    private JumpPlacesGameTests() {}

    private static final BlockPos MARKS = new BlockPos(551_000, 230, 0);
    private static final BlockPos HELM = new BlockPos(557_000, 230, 0);

    /**
     * "Mark here" in open space marks the body's own spot; held on a deck, the deck's middle, not the body's. A mark of a name already
     * taken moves it. Both marks outlive the body's death.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMarkAboardIsTheVesselsMiddleAndMarksOutliveADeath(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, MARKS, 3, () -> {
            space.getEntitiesOfClass(BodyHost.class, new AABB(MARKS).inflate(64.0)).forEach(Entity::discard);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, MARKS.getX() + 20.5, MARKS.getY(), MARKS.getZ() + 0.5);
            player.setData(ModAttachments.JUMP_PLACES, JumpPlaces.EMPTY);
            ServerPlayer respawned = null;
            HeldDecks.Deck deck = null;
            try {
                com.voidreclaimer.marks.Waypoint open = JumpMarks.mark(player, "Open").orElseThrow();
                helper.assertTrue(open.at().distanceTo(player.position()) < 1e-6 && open.dimension().equals(space.dimension()),
                        "a mark in open space is not the body's spot: " + open);

                deck = HeldDecks.build(space, MARKS, 2, new Quaterniond(), (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(2, 0, 2), 8));
                HeldDecks.heldAt(space, deck, player, deck.local(1.5, 0, 1.5));
                helper.assertTrue(Holds.of(player) != null, "the body is not held on the deck");
                Vector3dc middle = deck.ship().logicalPose().position();
                Vec3 vessel = new Vec3(middle.x(), middle.y(), middle.z());
                com.voidreclaimer.marks.Waypoint aboard = JumpMarks.mark(player, "Deck").orElseThrow();
                helper.assertTrue(aboard.at().distanceTo(vessel) < 1e-6 && aboard.at().distanceTo(player.position()) > 1.0,
                        "a mark aboard is not the vessel's middle: " + aboard + ", vessel " + vessel + ", body " + player.position());
                JumpMarks.mark(player, "open").orElseThrow();
                helper.assertTrue(com.voidreclaimer.marks.PlayerWaypoints.of(player).list().stream().map(com.voidreclaimer.marks.Waypoint::name).toList().equals(List.of("open", "Deck"))
                        && com.voidreclaimer.marks.PlayerWaypoints.of(player).named("Open").orElseThrow().at().distanceTo(vessel) < 1e-6, "a mark of a taken name did not move it: " + JumpMarks.of(player));
                helper.assertTrue(JumpMarks.unmark(player, "OPEN") && !JumpMarks.unmark(player, "Open"), "an unmark took nothing, or took a mark twice");
                JumpMarks.mark(player, "Open").orElseThrow();
                com.voidreclaimer.marks.Waypoints before = com.voidreclaimer.marks.PlayerWaypoints.of(player);

                Holds.release(player);
                TestPlayers.endSpawnProtection(player);
                player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
                helper.assertTrue(player.isDeadOrDying(), "the body did not die");
                respawned = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
                helper.assertTrue(com.voidreclaimer.marks.PlayerWaypoints.of(respawned).equals(before) && before.size() == 2,
                        "the marks did not outlive the death: " + com.voidreclaimer.marks.PlayerWaypoints.of(respawned) + ", were " + before);
                helper.succeed();
            } finally {
                if (deck != null) {
                    deck.remove(space);
                }
                space.getEntitiesOfClass(BodyHost.class, new AABB(MARKS).inflate(64.0)).forEach(Entity::discard);
                TestPlayers.remove(respawned != null ? respawned : player);
            }
        });
    }

    /** "Mark here" seated at a Helm on a deck, not held, marks the deck's middle: the vessel the player is aboard, as the game counts it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMarkAtAHelmIsItsVesselsMiddle(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, HELM, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, HELM, 2, new Quaterniond(),
                    (level, top) -> level.setBlock(top.offset(2, 0, 2), com.voidreclaimer.registry.ModBlocks.HELM.get().defaultBlockState(), 3));
            BlockPos helmPos = null;
            for (BlockPos pos : com.voidreclaimer.ship.Ships.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(pos) instanceof com.voidreclaimer.ship.HelmBlockEntity) {
                    helmPos = pos;
                }
            }
            helper.assertTrue(helmPos != null, "no Helm aboard the deck");
            Vec3 seat = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(helmPos));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1.0, seat.z);
            player.setData(ModAttachments.JUMP_PLACES, JumpPlaces.EMPTY);
            try {
                helper.assertTrue(((com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(helmPos)).seat(player)
                        && player.getVehicle() instanceof com.voidreclaimer.ship.HelmSeat, "the player is not seated at the deck's Helm: " + player.getVehicle());
                helper.assertTrue(Holds.of(player) == null, "the seated player is held, so the Helm is not what is tried");
                Vector3dc middle = deck.ship().logicalPose().position();
                Vec3 vessel = new Vec3(middle.x(), middle.y(), middle.z());
                com.voidreclaimer.marks.Waypoint helm = JumpMarks.mark(player, "  Helm\u00a7c  ").orElseThrow();
                helper.assertTrue(helm.at().distanceTo(vessel) < 1e-6, "a mark at the Helm is not the vessel's middle: " + helm + ", vessel " + vessel);
                helper.assertTrue(helm.name().equals("Helm"), "the name was not kept clean: '" + helm.name() + "'");
                helper.assertTrue(JumpMarks.mark(player, " \u00a7 ").isEmpty() && com.voidreclaimer.marks.PlayerWaypoints.of(player).list().size() == 1, "a name with nothing left was kept");
                helper.succeed();
            } finally {
                player.stopRiding();
                deck.remove(space);
                TestPlayers.remove(player);
            }
        });
    }
}
