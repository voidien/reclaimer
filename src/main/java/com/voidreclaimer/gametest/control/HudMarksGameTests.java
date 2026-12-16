package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.debug.PinsReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.marks.HudPins;
import com.voidreclaimer.marks.PinPlaces;
import com.voidreclaimer.network.PinPlacesPayload;
import com.voidreclaimer.registry.ModAttachments;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;

/** The "show on HUD" pins ({@code marks/HudMarks}, the {@code hud_marks} attachment): saved with the player, kept and sent to them. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HudMarksGameTests {
    private HudMarksGameTests() {}

    /** A pin in a dimension of a mod that is not here. */
    static final GlobalPos GONE_PLACE = GlobalPos.of(
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("gone_mod", "elsewhere")), new BlockPos(4, 70, -9));

    /**
     * Two pins with every field, one in deep space and one in a gone mod's dimension, and two waypoints: one with every field set, in a gone
     * mod's dimension with a gone mod's source, and one as "Mark here" makes it.
     */
    static HudMarks twoPins(GameTestHelper helper, BlockPos near) {
        HudMarks.Pin here = new HudMarks.Pin(GlobalPos.of(TestPlayers.deepSpace(helper).dimension(), near), Optional.of(new UUID(0x4D, 1)),
                Optional.of(Vec3.atCenterOf(near)), Optional.of(ResourceLocation.withDefaultNamespace("chest")));
        HudMarks.Pin gone = new HudMarks.Pin(GONE_PLACE, Optional.empty(), Optional.empty(),
                Optional.of(ResourceLocation.fromNamespaceAndPath("gone_mod", "machine")));
        com.voidreclaimer.marks.Waypoint shown = new com.voidreclaimer.marks.Waypoint("Gone hollow", GONE_PLACE.dimension(), new Vec3(1.25, -2, 3e7),
                0xABCDEF, true, ResourceLocation.fromNamespaceAndPath("gone_mod", "beacon"));
        com.voidreclaimer.marks.Waypoint plain = com.voidreclaimer.marks.Waypoint.mark("Home", TestPlayers.deepSpace(helper).dimension(), Vec3.atCenterOf(near));
        return HudMarks.NONE.with(here).flatMap(marks -> marks.with(gone)).orElseThrow()
                .withWaypoints(new com.voidreclaimer.marks.Waypoints(List.of(shown, plain), List.of()));
    }

    /** The pins a player is told of last, from the attachment syncs recorded, or null when none was sent. */
    private static HudMarks lastSent(ServerPlayer player, TestPlayers.Recorder got) {
        List<SyncAttachmentsPayload> syncs = got.all(SyncAttachmentsPayload.class);
        for (int i = syncs.size() - 1; i >= 0; i--) {
            SyncAttachmentsPayload sync = syncs.get(i);
            if (sync.types().equals(List.of(ModAttachments.HUD_MARKS.get()))) {
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(sync.syncPayload()), player.registryAccess());
                return buf.readBoolean() ? HudMarks.STREAM_CODEC.decode(buf) : null;
            }
        }
        return null;
    }

    /** Pins set are sent to their owner, and come back the same after a death and after a rejoin through the player file. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void pinsAreSentAndSurviveADeathAndARejoin(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 652_100.5, 120, 0.5);
        HudMarks marks = twoPins(helper, new BlockPos(652_100, 118, 3));
        TestPlayers.Recorder got = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
        player.setData(ModAttachments.HUD_MARKS, marks);
        HudMarks sent = lastSent(player, got);
        TestPlayers.stopRecording(player);
        ServerPlayer back = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        HudMarks afterDeath = back.getData(ModAttachments.HUD_MARKS);
        ServerPlayer rejoined = TestPlayers.rejoin(helper, back);
        HudMarks afterRejoin = rejoined.getData(ModAttachments.HUD_MARKS);
        TestPlayers.remove(rejoined);
        helper.assertTrue(marks.equals(sent), "the owner was sent " + sent + ", not " + marks);
        helper.assertTrue(marks.equals(afterDeath), "a death left " + afterDeath + " of " + marks);
        helper.assertTrue(marks.equals(afterRejoin), "a rejoin left " + afterRejoin + " of " + marks);
        helper.succeed();
    }

    /**
     * A pin in a gone mod's dimension and a pin that can't be read are both kept through a rejoin (extensibility rule 9), and the one that
     * can't be read is never sent to the client.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPinInAGoneModsDimensionAndAnUnreadPinAreKept(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 652_300.5, 120, 0.5);
        CompoundTag saved = (CompoundTag) HudMarks.CODEC.encodeStart(NbtOps.INSTANCE, twoPins(helper, new BlockPos(652_300, 118, 3))).getOrThrow();
        CompoundTag odd = new CompoundTag();
        odd.put("dimension", StringTag.valueOf("not a dimension!"));
        ((ListTag) saved.get("pins")).add(odd);
        HudMarks marks = HudMarks.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        TestPlayers.Recorder got = TestPlayers.record(player, SyncAttachmentsPayload.TYPE);
        player.setData(ModAttachments.HUD_MARKS, marks);
        HudMarks sent = lastSent(player, got);
        ServerPlayer back = TestPlayers.rejoin(helper, player);
        HudMarks read = back.getData(ModAttachments.HUD_MARKS);
        TestPlayers.remove(back);
        helper.assertTrue(marks.unread().size() == 1, "the odd pin was read: " + marks);
        helper.assertTrue(read.has(HudMarks.Pin.at(GONE_PLACE)), "the gone mod's pin went: " + read);
        helper.assertTrue(read.equals(marks), "a rejoin left " + read + " of " + marks);
        helper.assertTrue(sent != null && sent.unread().isEmpty() && sent.pins().equals(marks.pins()), "the client was sent " + sent);
        helper.succeed();
    }

    static final BlockPos PINS_SPOT = new BlockPos(652_500, 120, 0);

    /**
     * {@code debug pins} says what the resolve would make of each pin (a chest found where it stands, an empty place dropped, a gone mod's
     * dimension not read) and changes nothing: the pins stay as saved and the chest is given no id.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugPinsSaysWhatEachPinWouldDo(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, PINS_SPOT, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, PINS_SPOT.getX() + 0.5, PINS_SPOT.getY(), PINS_SPOT.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BlockPos chest = PINS_SPOT.offset(2, 0, 0);
            BlockPos empty = PINS_SPOT.offset(-2, 0, 0);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            HudMarks marks = HudMarks.NONE.with(HudMarks.Pin.at(GlobalPos.of(level.dimension(), chest)))
                    .flatMap(m -> m.with(HudMarks.Pin.at(GlobalPos.of(level.dimension(), empty))))
                    .flatMap(m -> m.with(HudMarks.Pin.at(GONE_PLACE))).orElseThrow();
            player.setData(ModAttachments.HUD_MARKS, marks);
            List<String> lines = PinsReadout.lines(player);
            String text = String.join("\n", lines);
            HudMarks after = player.getData(ModAttachments.HUD_MARKS);
            boolean chestGotId = BlockIdentity.existing(level.getBlockEntity(chest)).isPresent();
            TestPlayers.remove(player);
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(lines.size() == 7 && lines.get(0).contains("HUD pins: 3"), "the readout was:\n" + text);
            helper.assertTrue(lines.get(2).equals("     now: found at " + chest.getX() + " " + chest.getY() + " " + chest.getZ()
                    + ", world point " + chest.getX() + ".5 " + chest.getY() + ".5 " + chest.getZ() + ".5, no id (none given here; the resolve gives one if its block can hold one)"),
                    "the chest's pin read: " + lines.get(2));
            helper.assertTrue(lines.get(4).equals("     now: would drop: no block entity at its place"), "the empty place's pin read: " + lines.get(4));
            helper.assertTrue(lines.get(6).equals("     now: not read now: its dimension is not here"), "the gone mod's pin read: " + lines.get(6));
            helper.assertTrue(after.equals(marks), "the readout changed the pins: " + after);
            helper.assertTrue(!chestGotId, "the readout gave the chest an id");
            helper.succeed();
        });
    }

    /**
     * A player holding more than {@link HudMarks#MOST_PINS} pins that can be read (a save from a version with a higher cap, or a hand edit)
     * is sent the points of the first {@code MOST_PINS} only, which the payload can carry: a longer list fails to encode, and on a real
     * connection that drops the player at every join (review M2 of pin-positions-sync).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void seventeenPinsSendOnlyTheSixteenThatShow(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 652_700.5, 120, 0.5);
        List<HudMarks.Pin> pins = new ArrayList<>();
        for (int i = 0; i <= HudMarks.MOST_PINS; i++) {
            // Far off and never loaded, so each keeps its saved point and is sent it.
            BlockPos far = new BlockPos(9_652_700 + i * 64, 100, 9_000_000);
            pins.add(new HudMarks.Pin(GlobalPos.of(player.serverLevel().dimension(), far), Optional.of(new UUID(0x17, i)),
                    Optional.of(Vec3.atCenterOf(far)), Optional.of(ResourceLocation.withDefaultNamespace("chest"))));
        }
        player.setData(ModAttachments.HUD_MARKS, new HudMarks(pins, List.of(), com.voidreclaimer.marks.Waypoints.NONE));
        List<PinPlacesPayload.Place> places = HudPins.resolve(player);
        String encoded;
        try {
            PinPlacesPayload.STREAM_CODEC.encode(Unpooled.buffer(), new PinPlacesPayload(places));
            encoded = "encoded";
        } catch (RuntimeException e) {
            encoded = e.toString();
        }
        TestPlayers.remove(player);
        helper.assertTrue(places.size() == HudMarks.MOST_PINS && places.get(0).place().equals(pins.get(0).place()),
                "17 pins gave " + places.size() + " places: " + places);
        helper.assertTrue(encoded.equals("encoded"), "the places failed to encode: " + encoded);
        helper.succeed();
    }

    static final BlockPos FRESH_SPOT = new BlockPos(652_900, 120, 0);

    /**
     * A pin's block is looked for round the point last sent for it, not only its saved point, which trails it by up to {@link HudPins#SETTLE}:
     * a chest 20 blocks from the pin's saved place and point, past the search's reach, but at the point last sent, is found and the pin
     * kept (review M1 of pin-positions-sync: a set-down that moved the block past the reach from the saved point dropped the pin).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPinIsLookedForRoundThePointLastSent(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, FRESH_SPOT, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, FRESH_SPOT.getX() + 0.5, FRESH_SPOT.getY(), FRESH_SPOT.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BlockPos chest = FRESH_SPOT.offset(2, 0, 0);
            BlockPos stale = chest.offset(-20, 0, 0);
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            level.setBlock(stale, Blocks.AIR.defaultBlockState(), 3);
            UUID id = BlockIdentity.idOf(level.getBlockEntity(chest)).orElseThrow();
            GlobalPos place = GlobalPos.of(level.dimension(), stale);
            player.setData(ModAttachments.HUD_MARKS, new HudMarks(List.of(new HudMarks.Pin(place, Optional.of(id), Optional.of(Vec3.atCenterOf(stale)),
                    Optional.of(ResourceLocation.withDefaultNamespace("chest")))), List.of(), com.voidreclaimer.marks.Waypoints.NONE));
            PinPlaces.offer(player, List.of(new PinPlacesPayload.Place(place, Vec3.atCenterOf(chest))));
            HudPins.resolve(player);
            List<HudMarks.Pin> after = player.getData(ModAttachments.HUD_MARKS).pins();
            TestPlayers.remove(player);
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(after.size() == 1 && after.get(0).place().pos().equals(chest), "the pin round the point last sent reads " + after);
            helper.succeed();
        });
    }
}
