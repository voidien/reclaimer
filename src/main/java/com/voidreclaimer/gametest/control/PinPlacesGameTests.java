package com.voidreclaimer.gametest.control;

import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.control.LoadedNow;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.marks.HudPins;
import com.voidreclaimer.marks.PinPlaces;
import com.voidreclaimer.network.PinPlacesPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Pins far away ({@link com.voidreclaimer.marks.PinPlaces}, {@link PinPlacesPayload}, the Control Panel plan's PR 49): about once a
 * second the player is sent each pin's world point, only when one moved; a drifting ship's pin is not saved and re-synced whole every
 * second; an unloaded ship's pin keeps the point last sent and loads nothing. Through the real player tick ({@code doTick}), so the
 * once-a-second subscriber runs. Part of the Aeronautics suite, beside {@code HudPinsGameTests}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class PinPlacesGameTests {
    private PinPlacesGameTests() {}

    /**
     * A second of the player's own ticks: the pins are resolved and their points offered once in it. The level, not {@code doTick}, counts
     * an entity's {@code tickCount} ({@code tickNonPassenger}), so each tick here counts its own, as a second of the server's would.
     */
    private static void aSecond(ServerPlayer player) {
        for (int i = 0; i < HudPins.EVERY; i++) {
            player.tickCount++;
            player.doTick();
        }
    }

    private static List<PinPlacesPayload> placesSent(List<CustomPacketPayload> got) {
        return got.stream().filter(PinPlacesPayload.class::isInstance).map(PinPlacesPayload.class::cast).toList();
    }

    /** How many syncs of the pins ({@code hud_marks}) the player was sent; other attachments' are not counted. */
    private static long syncsSent(List<CustomPacketPayload> got) {
        return got.stream().filter(SyncAttachmentsPayload.class::isInstance).map(SyncAttachmentsPayload.class::cast)
                .filter(sync -> sync.types().contains(ModAttachments.HUD_MARKS.get())).count();
    }

    private static HudMarks.Pin onlyPin(ServerPlayer player) {
        List<HudMarks.Pin> pins = player.getData(ModAttachments.HUD_MARKS).pins();
        return pins.size() == 1 ? pins.get(0) : null;
    }

    private static void teleport(HeldDecks.Deck deck, double east) {
        var pose = deck.ship().logicalPose();
        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship())
                .teleport(new Vector3d(pose.position()).add(east, 0, 0), new Quaterniond(pose.orientation()));
    }

    /**
     * A deck with a chest, its player and the chest pinned by id at its world point; {@code body} gets the player, the deck, the chest's
     * plot place and the recording of what the player is sent ({@link PinPlacesPayload} and attachment syncs).
     */
    private record Rig(ServerPlayer player, HeldDecks.Deck deck, BlockPos plot, List<CustomPacketPayload> got) {}

    private static void withPinnedDeck(GameTestHelper helper, BlockPos pos, Consumer<Rig> body) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 20.5);
            BlockEntity chest = null;
            for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                if (entity instanceof ChestBlockEntity) {
                    chest = entity;
                }
            }
            if (chest == null) {
                deck.remove(space);
                TestPlayers.remove(player);
                helper.fail("no chest aboard the deck");
                return;
            }
            BlockPos plot = chest.getBlockPos();
            UUID id = BlockIdentity.idOf(chest).orElseThrow();
            HudMarks.Pin pin = new HudMarks.Pin(GlobalPos.of(space.dimension(), plot), Optional.of(id),
                    Optional.of(Ships.worldCentre(space, plot)), Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.CHEST)));
            player.setData(ModAttachments.HUD_MARKS, new HudMarks(List.of(pin), List.of(), com.voidreclaimer.marks.Waypoints.NONE));
            List<CustomPacketPayload> got = TestPlayers.record(player, PinPlacesPayload.TYPE, SyncAttachmentsPayload.TYPE);
            body.accept(new Rig(player, deck, plot, got));
        });
    }

    /**
     * Within a second the pin's point is sent; a second with nothing moved sends nothing; the deck moved 3 blocks sends the new point within
     * a second and saves nothing (no attachment sync, the saved point unchanged); moved 10 more, past {@link HudPins#SETTLE}, it is saved.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPinOnAMovingShipSendsItsNewPoint(GameTestHelper helper) {
        BlockPos pos = new BlockPos(885_000, 80, 23_000);
        withPinnedDeck(helper, pos, rig -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Runnable done = () -> {
                rig.deck().remove(space);
                TestPlayers.remove(rig.player());
            };
            try {
                Vec3 start = Ships.worldCentre(space, rig.plot());
                aSecond(rig.player());
                List<PinPlacesPayload> first = placesSent(rig.got());
                helper.assertTrue(first.size() == 1 && first.get(0).places().size() == 1
                        && first.get(0).places().get(0).world().distanceTo(start) < 0.01
                        && first.get(0).places().get(0).place().pos().equals(rig.plot()), "the first second sent " + first);
                rig.got().clear();
                aSecond(rig.player());
                helper.assertTrue(placesSent(rig.got()).isEmpty() && syncsSent(rig.got()) == 0, "a second with nothing moved sent "
                        + placesSent(rig.got()) + " and " + syncsSent(rig.got()) + " syncs of the pins");
            } catch (RuntimeException e) {
                done.run();
                throw e;
            }
            teleport(rig.deck(), 3.0);
            helper.runAfterDelay(5, () -> {
                try {
                    Vec3 drifted = Ships.worldCentre(space, rig.plot());
                    helper.assertTrue(drifted.x - 0.5 - pos.getX() > 2.5, "the deck did not move: the chest is at " + drifted);
                    HudMarks.Pin saved = onlyPin(rig.player());
                    aSecond(rig.player());
                    List<PinPlacesPayload> moved = placesSent(rig.got());
                    helper.assertTrue(moved.size() == 1 && moved.get(0).places().get(0).world().distanceTo(drifted) < 0.01,
                            "the moved deck's point was not sent within a second: " + moved + ", the chest at " + drifted);
                    helper.assertTrue(syncsSent(rig.got()) == 0 && saved.equals(onlyPin(rig.player())),
                            "a drift of 3 blocks saved and re-synced the pins: " + onlyPin(rig.player()));
                } catch (RuntimeException e) {
                    done.run();
                    throw e;
                }
                teleport(rig.deck(), 10.0);
                helper.runAfterDelay(5, () -> {
                    try {
                        Vec3 far = Ships.worldCentre(space, rig.plot());
                        rig.got().clear();
                        aSecond(rig.player());
                        HudMarks.Pin pin = onlyPin(rig.player());
                        helper.assertTrue(pin != null && pin.lastWorld().get().distanceTo(far) < 0.01 && syncsSent(rig.got()) == 1,
                                "a move of 13 blocks was not saved once: " + pin + " for " + far + ", syncs " + syncsSent(rig.got()));
                    } finally {
                        done.run();
                    }
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The deck moved 3 blocks (sent, not saved), then unloaded as Sable does: the pin keeps the point last sent, saved once now, nothing more
     * is sent, and the plot's chunk stays unloaded.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anUnloadedShipsPinKeepsItsLastPoint(GameTestHelper helper) {
        BlockPos pos = new BlockPos(886_000, 80, 23_000);
        withPinnedDeck(helper, pos, rig -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            aSecond(rig.player());
            teleport(rig.deck(), 3.0);
            helper.runAfterDelay(5, () -> {
                boolean unloaded = false;
                try {
                    Vec3 drifted = Ships.worldCentre(space, rig.plot());
                    rig.got().clear();
                    aSecond(rig.player());
                    helper.assertTrue(onlyPin(rig.player()).lastWorld().get().distanceTo(drifted) > 2.5, "the drift was saved already");
                    helper.assertTrue(placesSent(rig.got()).size() == 1 && PinPlaces.sentAt(rig.player(), onlyPin(rig.player()).place())
                                    .filter(sent -> sent.distanceTo(drifted) < 0.01).isPresent(),
                            "the drift to " + drifted + " was not sent: " + placesSent(rig.got()) + ", kept "
                                    + PinPlaces.sentAt(rig.player(), onlyPin(rig.player()).place()));
                    dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(rig.deck().ship(),
                            dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.UNLOADED);
                    unloaded = true;
                    helper.assertTrue(!LoadedNow.loaded(space, rig.plot()), "the unloaded deck's plot chunk is still loaded");
                    rig.got().clear();
                    aSecond(rig.player());
                    HudMarks.Pin pin = onlyPin(rig.player());
                    helper.assertTrue(pin != null && pin.lastWorld().get().distanceTo(drifted) < 0.01,
                            "the unloaded ship's pin did not keep the point last sent, " + drifted + ": " + pin);
                    helper.assertTrue(placesSent(rig.got()).isEmpty(), "an unloaded ship's pin sent " + placesSent(rig.got()));
                    rig.got().clear();
                    aSecond(rig.player());
                    helper.assertTrue(placesSent(rig.got()).isEmpty() && syncsSent(rig.got()) == 0,
                            "a second later the unloaded pin sent " + placesSent(rig.got()) + " and " + syncsSent(rig.got()) + " syncs");
                    helper.assertTrue(!LoadedNow.loaded(space, rig.plot()), "reading the pin loaded its plot's chunk");
                    helper.succeed();
                } finally {
                    if (!unloaded) {
                        rig.deck().remove(space);
                    }
                    TestPlayers.remove(rig.player());
                }
            });
        });
    }
}
