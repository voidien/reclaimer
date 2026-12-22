package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodiesAway;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.Outboxes;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A guest's parked body carried off while the guest is away (known issue guest-outbox-two-copies): their crash-safe copy and their list
 * follow it at their next login ({@link BodiesAway}), so the outbox's look finds it instead of making a second one where it was left.
 * The body's chunk really unloads here, since one still loaded is found wherever it is.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BodiesAwayGameTests {
    private BodiesAwayGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void aShellCarriedOffWithItsOwnerAwayIsThereOnceAtTheirNextLogin(GameTestHelper helper) {
        carriedOff(helper, new BlockPos(326_600, 80, 0), player -> {
            BodyHost shell = BodyHost.spawn(player.serverLevel(), player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            return shell.getUUID();
        }, body -> {
            ListTag items = new ListTag();
            items.add(new ItemStack(Items.DIAMOND, 7).save(body.registryAccess()));
            ((BodyHost) body).setItems(items);
        }, body -> body instanceof BodyHost shell && shell.items().toString().contains("minecraft:diamond"));
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void aDroneThatWentOnWithItsOwnerAwayIsThereOnceAtTheirNextLogin(GameTestHelper helper) {
        carriedOff(helper, new BlockPos(328_300, 80, 0), player -> {
            HelperDrone drone = HelperDrone.spawn(player.serverLevel(), player.position().add(0.0, 0.0, 4.0), HelperLinks.EMPTY, player.getUUID());
            helper.assertTrue(Links.link(player, drone) == Links.Result.LINKED, "no link to the drone");
            return drone.getUUID();
        }, body -> ((HelperDrone) body).setCarried(new ItemStack(Items.DIAMOND, 7)),
                body -> body instanceof HelperDrone drone && drone.carried().is(Items.DIAMOND));
    }

    /**
     * The player links to a body, wakes (so the outbox holds it) and leaves; the body is taken 1600 blocks off, given {@code load}, and its
     * chunk unloads; the player comes back and the outbox has its look, as in a new session.
     */
    private static void carriedOff(GameTestHelper helper, BlockPos origin, Function<ServerPlayer, UUID> link, java.util.function.Consumer<Entity> load,
            Predicate<Entity> loaded) {
        BlockPos spot = origin.offset(0, 0, 1_600);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            MinecraftServer server = space.getServer();
            UUID guest = player.getUUID();
            String name = player.getGameProfile().getName();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            UUID id = link.apply(player);
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            helper.assertTrue(Links.state(player).outbox(id).isPresent(), "nothing in the outbox");
            TestPlayers.remove(player);
            WaitSpots.waitsOn(helper, space, spot, "the place the body is taken to");
            TestAreas.inEntityTickingArea(helper, space, spot, 1, () -> {
                Entity body = space.getEntity(id);
                helper.assertTrue(body != null, "the body went with its owner");
                Vec3 there = Vec3.atCenterOf(spot);
                Vec3 last = there.add(3.0, 0.0, 0.0);
                body.teleportTo(there.x, there.y, there.z);
                load.accept(body);
                helper.runAfterDelay(25, () -> {
                    near(helper, server, guest, id, there, "the look once a second");
                    body.setPos(there.add(1.0, 0.0, 0.0));
                    BodiesAway.refresh(server);
                    near(helper, server, guest, id, there.add(1.0, 0.0, 0.0), "the server's stop");
                    body.setPos(last);
                    ChunkPos chunk = new ChunkPos(spot);
                    GameTestFilter.keepSaving(chunk.toLong());
                    for (long forced : space.getForcedChunks().toLongArray()) {
                        ChunkPos at = new ChunkPos(forced);
                        if (at.getChessboardDistance(chunk) <= 2) {
                            space.setChunkForced(at.x, at.z, false);
                        }
                    }
                    // Where the crash-safe copy and the list say the body is, at the login.
                    Vec3[] told = new Vec3[2];
                    helper.startSequence()
                            .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) == null && !space.areEntitiesLoaded(chunk.toLong()), "the body's chunk has not unloaded"))
                            .thenExecute(() -> {
                                near(helper, server, guest, id, last, "the unload");
                                ServerPlayer back = TestPlayers.joinAs(helper, guest, name);
                                LinkState state = Links.state(back);
                                told[0] = state.outbox(id).orElseThrow().at().position();
                                told[1] = state.known(id).orElseThrow().at().position();
                                helper.assertTrue(BodiesAway.of(server, guest).isEmpty(), "the login left lines: " + BodiesAway.of(server, guest));
                                Outboxes.lookAgain(id);
                            })
                            .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) != null, "the look has not brought the body in"))
                            .thenExecute(() -> {
                                Entity found = space.getEntity(id);
                                helper.assertTrue(found.position().distanceTo(last) < 4.0, "a body was made at " + found.position() + ", where it was left, not " + last);
                                helper.assertTrue(loaded.test(found), "the body found is the one from before, without what it was given");
                                helper.assertTrue(told[0].distanceTo(last) < 0.01, "the crash-safe copy said " + told[0] + " at the login, not where the body is, " + last);
                                helper.assertTrue(told[1].distanceTo(last) < 0.01, "the list said " + told[1] + " at the login, not where the body is, " + last);
                                found.discard();
                                ServerPlayer back = server.getPlayerList().getPlayer(guest);
                                back.setData(ModAttachments.LINK, LinkState.NONE);
                                TestPlayers.remove(back);
                                helper.succeed();
                            });
                });
            });
        });
    }

    /** A body and a drone destroyed for good while their owner is away stay gone: the look at the next login makes neither again. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void whatWentWithItsOwnerAwayIsNotMadeAgainAtTheirNextLogin(GameTestHelper helper) {
        BlockPos origin = new BlockPos(329_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            MinecraftServer server = space.getServer();
            UUID guest = player.getUUID();
            String name = player.getGameProfile().getName();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), guest);
            HelperDrone drone = HelperDrone.spawn(space, player.position().add(0.0, 0.0, -4.0), HelperLinks.EMPTY, guest);
            List<UUID> ids = List.of(shell.getUUID(), drone.getUUID());
            for (Entity body : List.of(shell, drone)) {
                helper.assertTrue((body instanceof BodyHost host ? Links.link(player, host) : Links.link(player, drone)) == Links.Result.LINKED, "no link to " + body);
                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake from " + body);
            }
            helper.assertTrue(ids.stream().allMatch(id -> Links.state(player).outbox(id).isPresent()), "nothing in the outbox");
            TestPlayers.remove(player);
            ids.forEach(id -> space.getEntity(id).remove(Entity.RemovalReason.KILLED));
            helper.runAfterDelay(25, () -> {
                ServerPlayer back = TestPlayers.joinAs(helper, guest, name);
                ids.forEach(Outboxes::lookAgain);
                helper.runAfterDelay(45, () -> {
                    List<UUID> again = ids.stream().filter(id -> space.getEntity(id) != null).toList();
                    LinkState state = Links.state(back);
                    again.forEach(id -> space.getEntity(id).discard());
                    back.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(back);
                    helper.assertTrue(again.isEmpty(), "made again after they were destroyed: " + again + " (the shell is " + ids.get(0) + ")");
                    helper.assertTrue(state.outboxes().isEmpty(), "a crash-safe copy outlived its body: " + state.outboxes().size());
                    helper.assertTrue(state.known(ids.get(0)).filter(LinkState.KnownShell::gone).isPresent() && state.known(ids.get(1)).isEmpty(),
                            "the list still has what went: " + state.shells());
                    helper.assertTrue(BodiesAway.of(server, guest).isEmpty(), "the login left lines: " + BodiesAway.of(server, guest));
                    helper.succeed();
                });
            });
        });
    }

    private static final UUID STOP_OWNER = new UUID(0x7E57L, 0xB0D1L);
    private static final UUID CRASH_OWNER = new UUID(0x7E57L, 0xB0D2L);
    private static final BlockPos STOP_ORIGIN = new BlockPos(331_000, 80, 0);
    private static final BlockPos CRASH_ORIGIN = new BlockPos(332_000, 80, 0);

    /** Where a body from {@code origin} is taken in the restart tests, the {@code leg}th time. */
    private static Vec3 taken(BlockPos origin, int leg) {
        return Vec3.atCenterOf(origin.offset(0, 0, leg * 1_600));
    }

    /** {@code owner} wakes from a shell at {@code origin} and leaves; it is taken to {@link #taken}'s first place, and a second later {@code next} runs. */
    private static void leftAndTaken(GameTestHelper helper, UUID owner, BlockPos origin, java.util.function.Consumer<BodyHost> next) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, origin, 1, () -> TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(taken(origin, 1)), 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, owner);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), owner);
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN && Links.state(player).outboxes().size() == 1, "nothing in the outbox");
            UUID id = Links.state(player).outboxes().get(0).shell();
            TestPlayers.remove(player);
            BodyHost left = (BodyHost) space.getEntity(id);
            Vec3 there = taken(origin, 1);
            left.teleportTo(there.x, there.y, there.z);
            helper.runAfterDelay(25, () -> {
                near(helper, space.getServer(), owner, id, there, "the look once a second");
                next.accept(left);
            });
        }));
    }

    /** {@code owner} logs in after the restart: their records say the body is at {@code at}, and the look finds it there and makes none. */
    private static void thereOnce(GameTestHelper helper, UUID owner, Vec3 at) {
        ServerPlayer player = TestPlayers.joinAs(helper, owner);
        ServerLevel space = TestPlayers.deepSpace(helper);
        LinkState state = Links.state(player);
        helper.assertTrue(state.outboxes().size() == 1, "the player file holds " + state.outboxes().size() + " crash-safe copies");
        UUID id = state.outboxes().get(0).shell();
        Vec3 told = state.outboxes().get(0).at().position();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) != null, "the look has not brought the body in"))
                .thenExecute(() -> {
                    Vec3 found = space.getEntity(id).position();
                    space.getEntity(id).discard();
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertTrue(told.distanceTo(at) < 0.01, "after the restart the crash-safe copy says " + told + ", not where the body is, " + at);
                    helper.assertTrue(found.distanceTo(at) < 4.0, "a body was made at " + found + ", not found at " + at);
                    helper.succeed();
                });
    }

    /** The server stops in the ordinary way with the owner away: where the body was at the very end is what their next login goes by. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyCarriedOffIsThereOnceAfterARestartBeforeRestart(GameTestHelper helper) {
        leftAndTaken(helper, STOP_OWNER, STOP_ORIGIN, shell -> {
            // Within its chunk, and no look comes before the stop: only what is written as the world closes knows this place.
            shell.setPos(taken(STOP_ORIGIN, 1).add(3.0, 0.0, 0.0));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyCarriedOffIsThereOnceAfterARestartAfterRestart(GameTestHelper helper) {
        thereOnce(helper, STOP_OWNER, taken(STOP_ORIGIN, 1).add(3.0, 0.0, 0.0));
    }

    /**
     * The world was saved with a line for the body, its owner came back, and the body was moved on before a crash, the overworld not saved
     * again: the old line must not take their records back to where the body no longer is, or it would be made there a second time.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aBodyMovedOnAfterALoginIsNotDoubledByACrashBeforeRestart(GameTestHelper helper) {
        leftAndTaken(helper, CRASH_OWNER, CRASH_ORIGIN, shell -> {
            ServerLevel space = (ServerLevel) shell.level();
            RestartTests.saveLevelData(space.getServer().overworld());
            Vec3 there = taken(CRASH_ORIGIN, 2);
            TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(there), 1, () -> {
                ServerPlayer back = TestPlayers.joinAs(helper, CRASH_OWNER);
                shell.teleportTo(there.x, there.y, there.z);
                helper.runAfterDelay(25, () -> {
                    Vec3 told = Links.state(back).outbox(shell.getUUID()).orElseThrow().at().position();
                    helper.assertTrue(told.distanceTo(there) < 0.01, "with its owner here the crash-safe copy says " + told + ", not " + there);
                    Links.saveNow(space.getServer());
                    space.save(null, true, false);
                    RestartTests.crash();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyMovedOnAfterALoginIsNotDoubledByACrashAfterRestart(GameTestHelper helper) {
        thereOnce(helper, CRASH_OWNER, taken(CRASH_ORIGIN, 2));
    }

    private static void near(GameTestHelper helper, MinecraftServer server, UUID guest, UUID id, Vec3 at, String who) {
        Map<UUID, BodiesAway.Spot> lines = BodiesAway.of(server, guest);
        helper.assertTrue(lines.keySet().equals(java.util.Set.copyOf(List.of(id))) && lines.get(id).at().position().distanceTo(at) < 0.01,
                who + " did not write the body down at " + at + ": " + BodiesAway.describe(lines));
    }
}
