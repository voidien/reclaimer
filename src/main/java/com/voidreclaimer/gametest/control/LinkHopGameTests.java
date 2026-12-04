package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.HopPicker;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A hop: from a seat at a station, straight from one shell to the next without waking (the owner's picks of 2026-11-16, the Antenna page). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LinkHopGameTests {
    private LinkHopGameTests() {}

    /**
     * A player linked from a seat at {@code pos} to a Drone, {@code first}, with a Mech, {@code next}, four blocks the other way. With
     * {@code station}, a Station Core stands two blocks east, listed before the link is made.
     */
    public record Scene(ServerPlayer player, ServerLevel level, BlockPos seat, BlockPos core, UUID first, UUID next) {
        public BodyHost nextShell() {
            return (BodyHost) level.getEntity(next);
        }

        public List<String> events() {
            return TestEventListeners.LINK_EVENTS.getOrDefault(player.getUUID(), List.of());
        }

        public void finish(GameTestHelper helper) {
            for (UUID id : List.of(first, next)) {
                if (level.getEntity(id) != null) {
                    level.getEntity(id).discard();
                }
            }
            level.removeBlock(seat, false);
            level.removeBlock(core, false);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        }
    }

    public static void linkedAtASeat(GameTestHelper helper, BlockPos pos, boolean station, BiConsumer<Scene, GameTestSequence> test) {
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BlockPos core = pos.east(2);
            level.setBlock(core, Blocks.AIR.defaultBlockState(), 3);
            if (station) {
                level.setBlock(core, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            }
            level.setBlock(pos, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            UplinkSeatBlockEntity seat = (UplinkSeatBlockEntity) level.getBlockEntity(pos);
            BodyHost first = BodyHost.spawn(level, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            BodyHost next = BodyHost.spawn(level, player.position().add(0.0, 0.0, -4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());
            Scene scene = new Scene(player, level, pos, core, first.getUUID(), next.getUUID());
            GameTestSequence sequence = helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(!station || level.getData(ModAttachments.STATIONS).seatShare(player.position(), Config.STATION_RANGE.get()) > 0.0,
                            "the Station Core was never listed"))
                    .thenExecute(() -> seat.connect(player, first.getUUID()))
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().filter(link -> link.shell().equals(first.getUUID())).isPresent(), "no link from the seat"));
            test.accept(scene, sequence);
        });
    }

    /**
     * A listener of the link's {@code ShellLinkEvent.Pre} breaks a Tether Anchor an outbox's body is clipped to: the clip it freed stays
     * freed once the link is made, the link writing the list as it is after the event, not as it was read before (known issue
     * {@code link-stale-state-after-event}).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anAnchorALinksListenerBreaksStaysLetGoInTheOutboxes(GameTestHelper helper) {
        linkWithAnAnchorBroken(helper, new BlockPos(390_400, 80, 7_000), false);
    }

    /** The same for a link to a helper drone (a drone takeover). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anAnchorADroneLinksListenerBreaksStaysLetGoInTheOutboxes(GameTestHelper helper) {
        linkWithAnAnchorBroken(helper, new BlockPos(391_800, 80, 7_000), true);
    }

    private static void linkWithAnAnchorBroken(GameTestHelper helper, BlockPos pos, boolean drone) {
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BlockPos anchor = pos.west(3);
            Vec3 at = player.position().add(0.0, 0.0, 4.0);
            net.minecraft.world.entity.Entity body = drone ? HelperDrone.spawn(level, at, HelperLinks.EMPTY, player.getUUID())
                    : BodyHost.spawn(level, at, HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            try {
                level.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
                LinkState.Outbox boxed = clippedOutbox(level, anchor);
                player.setData(ModAttachments.LINK, Links.state(player).withOutbox(boxed));
                breakMidMove(player, level, anchor);
                Links.Result result = body instanceof HelperDrone flown ? Links.link(player, flown) : Links.link(player, (BodyHost) body);
                helper.assertTrue(result == Links.Result.LINKED, "no link: " + result);
                helper.assertTrue(level.getBlockState(anchor).isAir(), "the listener never broke the anchor");
                TetherData now = tetherOf(Links.state(player).outbox(boxed.shell()).orElseThrow().body());
                helper.assertTrue(now != null && !now.clipped() && now.anchor().isEmpty(),
                        "the outbox's body is clipped again to the anchor a " + (drone ? "drone " : "") + "link's listener broke: " + now);
                helper.succeed();
            } finally {
                player.removeTag(TestEventListeners.MID_MOVE_TAG);
                TestEventListeners.MID_MOVE.remove(player.getUUID());
                if (!body.isRemoved()) {
                    body.discard();
                }
                level.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * The same for a hop: a listener of its {@code ShellLinkEvent.Pre} breaks the anchor the main body's saved tag and an outbox's body
     * are clipped to, and both stay freed once the player is in the next shell.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anAnchorAHopsListenerBreaksStaysLetGoInTheMainBodyAndTheOutboxes(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(390_800, 80, 7_000), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            ServerLevel level = scene.level();
            BlockPos anchor = scene.seat().west(3);
            try {
                level.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
                LinkState state = Links.state(player);
                LinkState.Link link = state.link().orElseThrow();
                LinkState.Outbox boxed = clippedOutbox(level, anchor);
                player.setData(ModAttachments.LINK, state.withLink(link.withHome(withTether(link.home(), clippedTo(level, anchor)))).withOutbox(boxed));
                breakMidMove(player, level, anchor);
                helper.assertTrue(Links.hop(player, scene.nextShell()) == Links.Result.LINKED, "no hop");
                helper.assertTrue(level.getBlockState(anchor).isAir(), "the listener never broke the anchor");
                LinkState after = Links.state(player);
                TetherData home = tetherOf(after.link().orElseThrow().home());
                helper.assertTrue(home != null && !home.clipped() && home.anchor().isEmpty(), "the main body's saved tag is clipped again to the anchor a hop's listener broke: " + home);
                TetherData box = tetherOf(after.outbox(boxed.shell()).orElseThrow().body());
                helper.assertTrue(box != null && !box.clipped() && box.anchor().isEmpty(), "the outbox's body is clipped again to the anchor a hop's listener broke: " + box);
            } finally {
                player.removeTag(TestEventListeners.MID_MOVE_TAG);
                TestEventListeners.MID_MOVE.remove(player.getUUID());
                level.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
            }
            scene.finish(helper);
        }));
    }

    /**
     * And for a wake to another level, which asks the travel event: a listener there breaks the anchor the main body's saved tag and an
     * outbox's body are clipped to, and the main body wakes let go, the outbox's body staying freed.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anAnchorAWakesTravelListenerBreaksStaysLetGoInTheMainBodyWoken(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(391_400, 80, 7_000), false, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            ServerLevel level = scene.level();
            ServerLevel earth = player.server.getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
            BlockPos anchor = scene.seat().west(3);
            try {
                helper.assertTrue(earth != null, "ruined_earth is not loaded");
                Vec3 there = new Vec3(391_400.5, 150.0, 7_000.5);
                earth.getChunk(Mth.floor(there.x) >> 4, Mth.floor(there.z) >> 4);
                level.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
                LinkState state = Links.state(player);
                LinkState.Link link = state.link().orElseThrow();
                LinkState.Outbox boxed = clippedOutbox(level, anchor);
                // The link as one made from Ruined Earth: the wake goes back there, asking the travel event first.
                LinkState.Link fromEarth = new LinkState.Link(link.shell(), link.epoch(), withTether(link.home(), clippedTo(level, anchor)),
                        new LinkState.Place(earth.dimension(), there, 0f, 0f));
                player.setData(ModAttachments.LINK, state.withLink(fromEarth).withOutbox(boxed));
                breakMidMove(player, level, anchor);
                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                player.hasChangedDimension();
                helper.assertTrue(level.getBlockState(anchor).isAir(), "the listener never broke the anchor");
                helper.assertTrue(player.serverLevel() == earth, "the wake did not go to Ruined Earth");
                TetherData worn = player.getData(ModAttachments.TETHER);
                helper.assertTrue(!worn.clipped() && worn.anchor().isEmpty(), "the main body woke clipped to the anchor a travel listener broke: " + worn);
                TetherData box = tetherOf(Links.state(player).outbox(boxed.shell()).orElseThrow().body());
                helper.assertTrue(box != null && !box.clipped() && box.anchor().isEmpty(), "the outbox's body is clipped again to the anchor a travel listener broke: " + box);
            } finally {
                player.removeTag(TestEventListeners.MID_MOVE_TAG);
                TestEventListeners.MID_MOVE.remove(player.getUUID());
                level.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
            }
            scene.finish(helper);
        }));
    }

    private static void breakMidMove(ServerPlayer player, ServerLevel level, BlockPos anchor) {
        midMove(player, mid -> level.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3));
    }

    private static void midMove(ServerPlayer player, java.util.function.Consumer<ServerPlayer> action) {
        TestEventListeners.MID_MOVE.put(player.getUUID(), action);
        player.addTag(TestEventListeners.MID_MOVE_TAG);
    }

    /**
     * A listener of a hop's {@code ShellLinkEvent.Pre} that wakes the player has the hop refused, before anything moves: the player stays
     * woken in the main body, the shell they were in back in the world and the next one left standing.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopWhoseListenerWakesThePlayerIsRefused(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(392_200, 80, 7_000), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            try {
                midMove(player, mid -> Links.wake(mid));
                Links.Result result = Links.hop(player, scene.nextShell());
                helper.assertTrue(result == Links.Result.CANCELLED, "a hop whose listener woke the player gave " + result);
                helper.assertTrue(!Links.state(player).linked(), "the player is linked again: " + Links.state(player).link());
                helper.assertTrue(scene.level().getEntity(scene.first()) != null, "the shell the player woke from is not back in the world");
                helper.assertTrue(scene.nextShell() != null && !scene.nextShell().isRemoved(), "the refused hop took the next shell");
            } finally {
                player.removeTag(TestEventListeners.MID_MOVE_TAG);
                TestEventListeners.MID_MOVE.remove(player.getUUID());
            }
            scene.finish(helper);
        }));
    }

    /**
     * A listener of a link's {@code ShellLinkEvent.Pre} that links the player to another shell has the first link refused: the main body
     * stays in the listener's link, and the first shell stays in the world.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLinkWhoseListenerLinksThePlayerElsewhereIsRefused(GameTestHelper helper) {
        BlockPos pos = new BlockPos(392_600, 80, 7_000);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BodyHost asked = BodyHost.spawn(level, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            BodyHost elsewhere = BodyHost.spawn(level, player.position().add(0.0, 0.0, -4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());
            UUID other = elsewhere.getUUID();
            try {
                midMove(player, mid -> Links.link(mid, elsewhere));
                Links.Result result = Links.link(player, asked);
                helper.assertTrue(result == Links.Result.ALREADY_LINKED, "a link whose listener linked the player elsewhere gave " + result);
                helper.assertTrue(Links.state(player).link().filter(link -> link.shell().equals(other)).isPresent(),
                        "the player is not in the listener's link: " + Links.state(player).link());
                helper.assertTrue(!asked.isRemoved(), "the refused link took its shell");
                helper.succeed();
            } finally {
                player.removeTag(TestEventListeners.MID_MOVE_TAG);
                TestEventListeners.MID_MOVE.remove(player.getUUID());
                for (BodyHost shell : java.util.List.of(asked, elsewhere)) {
                    if (!shell.isRemoved()) {
                        shell.discard();
                    }
                }
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    private static TetherData clippedTo(ServerLevel level, BlockPos anchor) {
        return TetherData.NONE.withClip(net.minecraft.core.GlobalPos.of(level.dimension(), anchor));
    }

    /** The saved copy of a body no longer in the world, its tag holding only a clip to {@code anchor}. */
    private static LinkState.Outbox clippedOutbox(ServerLevel level, BlockPos anchor) {
        return new LinkState.Outbox(UUID.randomUUID(), 3L, withTether(new CompoundTag(), clippedTo(level, anchor)),
                new LinkState.Place(level.dimension(), Vec3.atCenterOf(anchor), 0f, 0f), false);
    }

    private static CompoundTag withTether(CompoundTag body, TetherData tether) {
        CompoundTag tag = body.copy();
        tag.put("tether", TetherData.CODEC.encodeStart(NbtOps.INSTANCE, tether).getOrThrow());
        return tag;
    }

    @org.jetbrains.annotations.Nullable
    private static TetherData tetherOf(CompoundTag body) {
        net.minecraft.nbt.Tag tether = body.get("tether");
        return tether == null ? null : TetherData.CODEC.parse(NbtOps.INSTANCE, tether).result().orElse(null);
    }

    public static int ingots(BodyHost shell) {
        int count = 0;
        for (int i = 0; i < shell.items().size(); i++) {
            ItemStack stack = ItemStack.parseOptional(shell.registryAccess(), shell.items().getCompound(i));
            count += stack.is(Items.IRON_INGOT) ? stack.getCount() : 0;
        }
        return count;
    }

    /**
     * The hop by the player's list, as the picker asks for it: the player wears the next shell where it stood, the one left is back in
     * the world with what it carried and its link number, on record in the outbox, and the link keeps its seat, start and main body. A
     * wake then lands at the seat in the main body, and puts the second shell back. A listener on Started hears the hop, and nothing ends.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopAtAStationGoesStraightToTheNextShell(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(388_000, 80, 0), true, (scene, sequence) -> {
            ServerPlayer player = scene.player();
            ServerLevel level = scene.level();
            AtomicReference<Links.Result> result = new AtomicReference<>();
            AtomicReference<LinkState.Link> before = new AtomicReference<>();
            long nextEpoch = scene.nextShell().epoch();
            Chassis mech = Bodies.chassis(level.registryAccess(), Bodies.data(scene.nextShell()));
            Vec3 nextAt = scene.nextShell().position();
            sequence.thenExecute(() -> {
                        before.set(Links.state(player).link().orElseThrow());
                        player.getInventory().clearContent();
                        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 3));
                        Links.requestHop(player, scene.next(), result::set);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(result.get() != null, "the hop never ran"))
                    .thenExecute(() -> {
                        helper.assertTrue(result.get() == Links.Result.LINKED, "the hop ended " + result.get());
                        LinkState state = Links.state(player);
                        LinkState.Link link = state.link().orElseThrow();
                        LinkState.Link was = before.get();
                        helper.assertTrue(link.shell().equals(scene.next()), "the link is to " + link.shell());
                        helper.assertTrue(link.epoch() == nextEpoch + 1, "the link number is " + link.epoch() + ", the shell's was " + nextEpoch);
                        helper.assertTrue(link.seat().equals(was.seat()) && link.since() == was.since() && link.from().equals(was.from()) && link.home().equals(was.home()),
                                "the hop changed the main body's side of the link: " + was + " became " + link);
                        helper.assertTrue(level.getEntity(scene.next()) == null, "the shell worn is still in the world");
                        helper.assertTrue(Bodies.chassis(level.registryAccess(), Bodies.data(player)).equals(mech), "the player does not wear the Mech");
                        helper.assertTrue(player.position().distanceTo(nextAt) < 0.01, "the player is at " + player.position() + ", the Mech stood at " + nextAt);
                        helper.assertFalse(player.getInventory().contains(new ItemStack(Items.IRON_INGOT)), "the Drone's ingots came along");
                        helper.assertTrue(level.getEntity(scene.first()) instanceof BodyHost, "the shell left is not back in the world");
                        BodyHost left = (BodyHost) level.getEntity(scene.first());
                        helper.assertTrue(left.role() == HostRole.SHELL && left.epoch() == was.epoch(), "the shell left is a " + left.role() + " at " + left.epoch());
                        helper.assertTrue(ingots(left) == 3, "the shell left holds " + ingots(left) + " of 3 ingots");
                        helper.assertTrue(state.outbox(scene.first()).filter(outbox -> outbox.epoch() == was.epoch()).isPresent(), "the shell left is not in the outbox");
                        helper.assertTrue(state.known(scene.first()).filter(known -> !known.wrecked() && !known.gone()).isPresent(), "the list lost the shell left");
                        helper.assertTrue(scene.events().equals(List.of("started", "hopped from " + scene.first())), "reported " + scene.events());
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        helper.assertTrue(player.position().distanceTo(was.from().position()) < 0.01, "the wake landed at " + player.position());
                        helper.assertFalse(Bodies.chassis(level.registryAccess(), Bodies.data(player)).equals(mech), "the main body is still the Mech");
                        helper.assertTrue(level.getEntity(scene.next()) instanceof BodyHost, "the wake did not put the Mech back");
                        helper.assertTrue(scene.events().equals(List.of("started", "hopped from " + scene.first(), "ended LEFT")), "reported " + scene.events());
                        scene.finish(helper);
                    });
        });
    }

    /** Away from a station a hop is refused, by the list and on the spot, and so is one to the shell the player is in: nothing moves. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopNeedsASeatAtAStation(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(388_400, 80, 0), false, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            AtomicReference<Links.Result> asked = new AtomicReference<>();
            Links.requestHop(player, scene.next(), asked::set);
            helper.assertTrue(asked.get() == Links.Result.NOT_AT_STATION, "a hop by the list away from a station: " + asked.get());
            helper.assertTrue(Links.hop(player, scene.nextShell()) == Links.Result.NOT_AT_STATION, "a hop away from a station went ahead");
            Links.requestHop(player, scene.first(), asked::set);
            helper.assertTrue(asked.get() == Links.Result.SAME_SHELL, "a hop to the shell worn: " + asked.get());
            refusedChangedNothing(helper, scene);
        }));
    }

    /** A seat broken while the player is away takes the perk with it, at a station too. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopNeedsTheSeatToStand(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(388_800, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            scene.level().removeBlock(scene.seat(), false);
            helper.assertTrue(Links.hop(scene.player(), scene.nextShell()) == Links.Result.NOT_AT_STATION, "a hop from a broken seat went ahead");
            refusedChangedNothing(helper, scene);
        }));
    }

    /**
     * A wake asked for before a hop runs comes first: it is for the shell worn, and a lost body's must not land on the next one. The hop
     * is refused, and the wake then puts the first shell back.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopWaitsForAWakeAlreadyAsked(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(389_000, 80, 0), true, (scene, sequence) -> {
            ServerPlayer player = scene.player();
            AtomicReference<Links.Result> woken = new AtomicReference<>();
            sequence.thenExecute(() -> {
                        Links.requestWake(player, woken::set);
                        Links.Result hop = Links.hop(player, scene.nextShell());
                        helper.assertTrue(hop == Links.Result.WAKING, "a hop beside a wake asked for first ended " + hop + ", not WAKING");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(woken.get() != null, "the wake never ran"))
                    .thenExecute(() -> {
                        helper.assertTrue(woken.get() == Links.Result.WOKEN, "the wake ended " + woken.get());
                        helper.assertTrue(scene.level().getEntity(scene.first()) instanceof BodyHost, "the wake did not put the first shell back");
                        helper.assertTrue(scene.nextShell() != null && !scene.nextShell().isRemoved(), "the next shell was taken");
                        helper.assertTrue(scene.events().equals(List.of("started", "ended LEFT")), "reported " + scene.events());
                        scene.finish(helper);
                    });
        });
    }

    /**
     * A failure partway through a hop is undone: the player stays in the first shell where they were, with what it carried, no copy of
     * it stands in the world, the next shell is untouched, and nothing ends. The hop can then be tried again.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFailureDuringAHopIsUndone(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(389_800, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 3));
            ItemCensus everything = census(scene);
            Vec3 at = player.position();
            player.addTag(TestEventListeners.THROW_ON_BODY_CHANGE);
            helper.assertTrue(Links.hop(player, scene.nextShell()) == Links.Result.FAILED, "the failure was not reported");
            helper.assertTrue(Links.state(player).link().filter(link -> link.shell().equals(scene.first())).isPresent(), "the link moved");
            helper.assertTrue(scene.level().getEntity(scene.first()) == null, "a copy of the first shell is in the world while the player wears it");
            helper.assertTrue(Links.state(player).outbox(scene.first()).isEmpty(), "the first shell is left in the outbox");
            helper.assertTrue(scene.nextShell() != null && !scene.nextShell().isRemoved(), "the next shell was taken");
            helper.assertTrue(player.position().distanceTo(at) < 0.01, "the player did not stay: " + player.position());
            helper.assertTrue(census(scene).equals(everything), "items changed: " + census(scene) + ", were " + everything);
            helper.assertTrue(scene.events().equals(List.of("started")), "reported " + scene.events());
            helper.assertTrue(Links.hop(player, scene.nextShell()) == Links.Result.LINKED, "the hop cannot be tried again");
            scene.finish(helper);
        }));
    }

    /** What the player, the main body in the link and the next shell carry between them. */
    private static ItemCensus census(Scene scene) {
        var access = scene.player().registryAccess();
        ItemCensus home = ItemCensus.of(BodySnapshot.load(Links.state(scene.player()).link().orElseThrow().home(), access).orElseThrow(), access);
        return ItemCensus.of(scene.player()).plus(home).plus(ItemCensus.of(BodySnapshot.of(scene.nextShell()), access));
    }

    /**
     * A listener of {@code ShellLinkEvent.Pre} refuses a hop as it does a link, and nothing moves. Let through, a hop there and back
     * leaves only the second shell in the outbox: the first one's record goes as the player takes it again.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aListenerRefusesAHopAndAHopThereAndBackKeepsOneOutbox(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(390_200, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            player.addTag(TestEventListeners.REFUSE_LINK);
            helper.assertTrue(Links.hop(player, scene.nextShell()) == Links.Result.CANCELLED, "a refused hop went ahead");
            helper.assertTrue(Links.state(player).link().filter(link -> link.shell().equals(scene.first())).isPresent(), "a refused hop changed the link");
            helper.assertTrue(scene.nextShell() != null && !scene.nextShell().isRemoved(), "a refused hop took the shell");
            player.removeTag(TestEventListeners.REFUSE_LINK);
            helper.assertTrue(Links.hop(player, scene.nextShell()) == Links.Result.LINKED, "no hop there");
            BodyHost first = (BodyHost) scene.level().getEntity(scene.first());
            helper.assertTrue(first != null, "the first shell is not back in the world");
            helper.assertTrue(Links.hop(player, first) == Links.Result.LINKED, "no hop back");
            LinkState state = Links.state(player);
            helper.assertTrue(state.link().filter(link -> link.shell().equals(scene.first())).isPresent(), "the link is not back to the first shell");
            helper.assertTrue(state.outboxes().size() == 1 && state.outbox(scene.next()).isPresent(), "the outboxes are " + state.outboxes());
            helper.assertTrue(scene.level().getEntity(scene.first()) == null, "the first shell is in the world while the player wears it");
            helper.assertTrue(scene.nextShell() != null, "the second shell is not back in the world");
            helper.assertTrue(scene.events().equals(List.of("started", "hopped from " + scene.first(), "hopped from " + scene.next())), "reported " + scene.events());
            scene.finish(helper);
        }));
    }

    /**
     * The hop picker's rows: the shells a hop reaches, measured from the seat (as a hop's signal is read), not from the shell worn, and
     * without the shell worn, each with the number the seat gives it. A pick hops; the shell left is then the one listed.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theHopPickerListsFromTheSeatAndAPickHops(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(390_600, 80, 0), true, (scene, sequence) -> {
            ServerPlayer player = scene.player();
            sequence.thenExecute(() -> {
                        List<ShellRow> rows = Signal.hopRows(player);
                        helper.assertTrue(rows.size() == 1 && rows.get(0).shell().equals(scene.next()), "the hop rows are " + rows);
                        ShellRow row = rows.get(0);
                        helper.assertTrue(Math.abs(row.distance() - 4.0) < 0.5, "the next shell is listed " + row.distance() + " blocks off, not 4 from the seat");
                        helper.assertTrue(row.ready() && row.number() == number(player, scene.next()), "the row: " + row);
                        HopPicker.pick(player, scene.next());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().filter(link -> link.shell().equals(scene.next())).isPresent(), "the pick did not hop"))
                    .thenExecute(() -> {
                        List<ShellRow> rows = Signal.hopRows(player);
                        helper.assertTrue(rows.size() == 1 && rows.get(0).shell().equals(scene.first()) && rows.get(0).number() == number(player, scene.first()),
                                "after the hop the rows are " + rows);
                        scene.finish(helper);
                    });
        });
    }

    /** The shell's place on the player's list, from 1, as the seat numbers it. */
    private static int number(ServerPlayer player, UUID shell) {
        List<LinkState.KnownShell> shells = Links.state(player).shells();
        for (int i = 0; i < shells.size(); i++) {
            if (shells.get(i).shell().equals(shell)) {
                return i + 1;
            }
        }
        return -1;
    }

    /**
     * A shell left by a hop or a wake goes on the list as passing the signal on ({@code KnownShell.relays}, the Range Module, part 2)
     * only if it was left wearing a Range Module with the power for it, and a look at it from the world agrees ({@code Links.seen}, as
     * each level save takes it): the Drone left by a hop with one fitted is; the Mech left by a wake without one is not; nor, then,
     * is the Drone left by a wake in low power; a new shell the list first sees wearing one is.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellLeftWearingAPoweredRangeModuleIsListedAsPassingTheSignalOn(GameTestHelper helper) {
        linkedAtASeat(helper, new BlockPos(391_000, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            helper.assertTrue(Bodies.view(player).mounts().stream().anyMatch(mount -> mount.kind() == com.voidreclaimer.api.body.ModuleKind.SENSOR),
                    "the Drone has no sensor mount");
            TestPlayers.installModule(player, com.voidreclaimer.api.body.ModuleKind.SENSOR, 0, new ItemStack(com.voidreclaimer.registry.ModItems.RANGE_MODULE.get()));
            helper.assertTrue(Links.hop(player, scene.nextShell()) == Links.Result.LINKED, "no hop");
            LinkState.KnownShell drone = Links.state(player).known(scene.first()).orElseThrow();
            helper.assertTrue(drone.relays(), "the Drone left with a powered Range Module is not listed as passing the signal on: " + drone);
            BodyHost left = (BodyHost) scene.level().getEntity(scene.first());
            helper.assertTrue(left != null && com.voidreclaimer.link.RangeModule.carries(left), "the Drone back in the world does not carry the signal on");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            helper.assertTrue(!Links.state(player).known(scene.next()).orElseThrow().relays(), "the Mech left without a Range Module is listed as passing the signal on");
            helper.assertTrue(Links.state(player).known(scene.first()).orElseThrow().relays(), "a wake from another shell dropped the Drone's mark");

            helper.assertTrue(Links.link(player, left) == Links.Result.LINKED, "no link back to the Drone");
            com.voidreclaimer.energy.EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(0f, energy.capacity(), true));
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no second wake");
            helper.assertTrue(!Links.state(player).known(scene.first()).orElseThrow().relays(), "the Drone left in low power is listed as passing the signal on");

            player.setData(ModAttachments.ENERGY, energy);
            TestPlayers.installModule(player, com.voidreclaimer.api.body.ModuleKind.SENSOR, 0, new ItemStack(com.voidreclaimer.registry.ModItems.RANGE_MODULE.get()));
            BodyHost spawned = BodyHost.spawn(scene.level(), player.position().add(0.0, 3.0, 0.0), HostRole.SHELL, Bodies.data(player), player.getUUID());
            boolean listed = Links.state(player).known(spawned.getUUID()).filter(LinkState.KnownShell::relays).isPresent();
            spawned.discard();
            helper.assertTrue(listed, "a shell the list first saw wearing a powered Range Module is not listed as passing the signal on");
            scene.finish(helper);
        }));
    }

    private static void refusedChangedNothing(GameTestHelper helper, Scene scene) {
        helper.assertTrue(Links.state(scene.player()).link().filter(link -> link.shell().equals(scene.first())).isPresent(), "a refused hop changed the link");
        helper.assertTrue(scene.nextShell() != null && !scene.nextShell().isRemoved(), "a refused hop took the shell");
        helper.assertTrue(scene.events().equals(List.of("started")), "reported " + scene.events());
        scene.finish(helper);
    }
}
