package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A flying body's wrench with the thrust-down key held ({@code flight/WrenchInFlight}; {@code docs/design/ui.md}, "Nanite Range"): it picks up what
 * a sneaking one does, for a body that hovers against the block it clicks, and is refused where a sneaking player's is.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WrenchInFlightGameTests {
    /** What a tick of the thrust-down key adds to a starter Drone. */
    private static final double THRUST = 0.03;
    /** Beside the fast ship: the tick of the clicks, a second and more into its flight, and how far a tick the body that passes sinks. */
    private static final int CLICK = 26;
    private static final double SINK = 0.2;

    private WrenchInFlightGameTests() {}

    private static ServerPlayer body(GameTestHelper helper, Vec3 at) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
        player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
        return player;
    }

    private static void key(ServerPlayer player, boolean down) {
        player.setData(ModAttachments.FLIGHT_INPUT, down ? FlightInput.of(false, false, false, false, false, true) : FlightInput.NONE);
    }

    private static void click(ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ()), Direction.NORTH, pos, false));
    }

    /** Lets go of the key and hovers at {@code at} long enough for the server to have seen it still. */
    private static void hover(ServerPlayer player, Vec3 at) {
        key(player, false);
        for (int i = 0; i < 8; i++) {
            player.setPos(at);
            player.doTick();
        }
    }

    /** Sinks {@code ticks} ticks from {@code speed} a tick, as the thrust-down key drives a Drone when it is held. */
    private static void sink(ServerPlayer player, int ticks, double speed, boolean held) {
        key(player, held);
        for (int i = 1; i <= ticks; i++) {
            player.setPos(player.position().add(0, -(speed + (held ? THRUST * i : 0)), 0));
            player.doTick();
        }
    }

    private static int count(ServerPlayer player, BlockState state) {
        return player.getInventory().countItem(state.getBlock().asItem());
    }

    private static long told(List<Packet<?>> said) {
        return said.stream().filter(packet -> packet instanceof ClientboundSystemChatPacket line && line.overlay()
                && line.content().getContents() instanceof TranslatableContents words && words.getKey().equals("message.void_reclaimer.wrench_in_flight")).count();
    }

    /**
     * A hovering body that presses the thrust-down key and clicks five ticks later has the block, a machine of Create's or a block of the game's in
     * its tag alike; without the key, or half a second and more into the press, or sinking already as it pressed, the block stays, and the last two say why.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHoveringBodysWrenchPicksABlockUp(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_806_000, 230, 4_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> {
            Vec3 at = new Vec3(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 1.5);
            ServerPlayer player = body(helper, at);
            var heard = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            try {
                for (Block block : List.of(AllBlocks.COGWHEEL.get(), Blocks.REDSTONE_LAMP)) {
                    BlockState state = block.defaultBlockState();
                    space.setBlock(pos, state, Block.UPDATE_ALL);
                    hover(player, at);
                    click(player, pos);
                    helper.assertTrue(space.getBlockState(pos).is(block) && count(player, state) == 0, block + " went with no key held");

                    sink(player, 20, 0, true);
                    click(player, pos);
                    helper.assertTrue(space.getBlockState(pos).is(block), block + " went for a body twenty ticks into its fall");
                    helper.assertTrue(told(heard) == 1, "it was told why " + told(heard) + " times");

                    hover(player, at);
                    sink(player, 6, 0.25, false);
                    sink(player, 2, 0.25, true);
                    click(player, pos);
                    helper.assertTrue(space.getBlockState(pos).is(block), block + " went for a body that sank past it at 5 blocks a second");
                    helper.assertTrue(told(heard) == 2, "sinking past, it was told why " + told(heard) + " times");

                    hover(player, at);
                    sink(player, 5, 0, true);
                    click(player, pos);
                    helper.assertTrue(space.getBlockState(pos).isAir() && count(player, state) == 1,
                            "five ticks after the key a hovering body has " + count(player, state) + " of " + block + ", and there stands " + space.getBlockState(pos));
                    helper.assertTrue(!player.isShiftKeyDown() && player.getMainHandItem().is(AllItems.WRENCH.get()), "it still sneaks, or lost its wrench");
                    heard.clear();
                }
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Where a sneaking wrench is refused, so is this one: in adventure mode, by a claim that refuses the click, and by one that refuses the break. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void whatRefusesASneakingWrenchRefusesAFlyingOne(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_807_000, 230, 4_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> {
            Vec3 at = new Vec3(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 1.5);
            ServerPlayer player = body(helper, at);
            try {
                BlockState state = AllBlocks.COGWHEEL.getDefaultState();
                space.setBlock(pos, state, Block.UPDATE_ALL);
                hover(player, at);
                key(player, true);
                player.getAbilities().mayBuild = false;
                click(player, pos);
                player.getAbilities().mayBuild = true;
                stays(helper, player, pos, state, "adventure mode");
                boolean[] sneaked = {false};
                refusing(PlayerInteractEvent.RightClickBlock.class, event -> {
                    if (event.getEntity() == player) {
                        sneaked[0] = player.isShiftKeyDown();
                        event.setCanceled(true);
                    }
                }, () -> click(player, pos));
                stays(helper, player, pos, state, "a claim's no to the click");
                helper.assertTrue(sneaked[0], "a claim is not shown a sneaking click");
                refusing(BlockEvent.BreakEvent.class, event -> {
                    if (event.getPlayer() == player) {
                        event.setCanceled(true);
                    }
                }, () -> click(player, pos));
                stays(helper, player, pos, state, "a claim's no to the break");
                click(player, pos);
                helper.assertTrue(space.getBlockState(pos).isAir() && count(player, state) == 1, "with nothing to refuse it the block stays, so this shows nothing");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    private static void stays(GameTestHelper helper, ServerPlayer player, BlockPos pos, BlockState state, String past) {
        helper.assertTrue(player.serverLevel().getBlockState(pos).is(state.getBlock()) && count(player, state) == 0, "the wrench took the block past " + past);
        helper.assertTrue(!player.isShiftKeyDown(), "after " + past + " the player still sneaks");
    }

    private static <T extends Event & ICancellableEvent> void refusing(Class<T> type, Consumer<T> refuses, Runnable then) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, refuses);
        try {
            then.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(refuses);
        }
    }

    /**
     * Beside a ship going 40 blocks a second, long after the key went down, a body that keeps up with it takes a block off it, though its last move comes a
     * tick late; one that sinks past at 4 blocks a second does not, nor one still in the world while the ship flies past.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void stillIsAgainstTheShipTheBlockIsOn(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_808_000, 230, 4_000);
        // The ship flies about 50 blocks east: its way is loaded and empty.
        for (int x = 0; x <= 6; x++) {
            for (int z = -1; z <= 1; z++) {
                space.setChunkForced((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z, true);
            }
        }
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            for (BlockPos on : BlockPos.betweenClosed(pos.offset(0, -8, -8), pos.offset(72, 8, 8))) {
                if (!space.getBlockState(on).isAir()) {
                    space.setBlock(on, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            BlockState state = AllBlocks.COGWHEEL.getDefaultState();
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, state, Block.UPDATE_ALL));
            BlockPos cog = BlockPos.containing(deck.top().x, deck.top().y + 0.5, deck.top().z);
            Vec3 beside = deck.top().add(0, 0.5, -3);
            helper.runAfterDelay(10, () -> {
                ServerPlayer with = body(helper, deck.world(beside));
                ServerPlayer sinks = body(helper, deck.world(beside).add(0, SINK * CLICK, 0));
                ServerPlayer left = body(helper, deck.world(beside).add(2 * CLICK, 0, 0));
                ShipSpeed.set(deck.ship(), new Vec3(40, 0, 0));
                along(helper, deck, List.of(with, sinks, left), beside, cog, state, 0);
            });
        });
    }

    private static void along(GameTestHelper helper, HeldDecks.Deck deck, List<ServerPlayer> bodies, Vec3 beside, BlockPos cog, BlockState state, int tick) {
        ServerPlayer with = bodies.get(0), sinks = bodies.get(1), left = bodies.get(2);
        ServerLevel space = with.serverLevel();
        Runnable tidy = () -> {
            deck.remove(space);
            bodies.forEach(TestPlayers::remove);
        };
        try {
            if (tick < CLICK) {
                with.setPos(deck.world(beside));
            }
            sinks.setPos(deck.world(beside).add(0, SINK * (CLICK - tick), 0));
            for (ServerPlayer body : bodies) {
                key(body, tick >= CLICK - 15);
                body.doTick();
            }
            if (tick == CLICK) {
                helper.assertTrue(space.getBlockState(cog).is(state.getBlock()), "the cogwheel is not aboard, so this shows nothing: " + space.getBlockState(cog));
                click(left, cog);
                helper.assertTrue(space.getBlockState(cog).is(state.getBlock()), "a ship that flies past at " + deck.speed() + " lost its block to a body still in the world");
                click(sinks, cog);
                helper.assertTrue(space.getBlockState(cog).is(state.getBlock()), "a body that sank past at 4 blocks a second beside a ship going " + deck.speed() + " took its block");
                click(with, cog);
                helper.assertTrue(space.getBlockState(cog).isAir() && count(with, state) == 1,
                        "beside a ship going " + deck.speed() + " a body at its speed has " + count(with, state) + ", and there stands " + space.getBlockState(cog));
            }
        } catch (RuntimeException e) {
            tidy.run();
            throw e;
        }
        if (tick == CLICK) {
            tidy.run();
            helper.succeed();
            return;
        }
        helper.runAfterDelay(1, () -> along(helper, deck, bodies, beside, cog, state, tick + 1));
    }
}
