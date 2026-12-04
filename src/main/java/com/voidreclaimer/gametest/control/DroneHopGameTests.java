package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.debug.UnreadReadout;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The hop to and from a drone (drone takeover 2c): from a seat at a station, straight from a shell to one of your helper drones and on,
 * each body left put back as what it was.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DroneHopGameTests {
    private DroneHopGameTests() {}

    private static HelperDrone drone(LinkHopGameTests.Scene scene, Vec3 at, UUID owner, int cobblestone) {
        HelperDrone drone = HelperDrone.spawn(scene.level(), at, HelperLinks.EMPTY, owner);
        drone.setCarried(new ItemStack(Items.COBBLESTONE, cobblestone));
        return drone;
    }

    private static void finish(GameTestHelper helper, LinkHopGameTests.Scene scene) {
        AABB area = new AABB(scene.seat()).inflate(32.0);
        scene.level().getEntitiesOfClass(HelperDrone.class, area).forEach(Entity::discard);
        scene.level().getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
        scene.player().getInventory().clearContent();
        scene.finish(helper);
    }

    private static int count(List<ItemStack> stacks, net.minecraft.world.item.Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /**
     * A hop by the list from a shell to a drone takes the drone as a link does: its stack in slot 0, the link at its new number with the
     * seat, start and main body unchanged, the shell left back in the world. A hop on from the drone body puts the drone back where its body
     * was, with what slot 0 holds and its outbox and row at the link's number; anything else the body held goes into the main body in the
     * link, and home with the wake. Every hop is reported.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopToADroneAndOnPutsEachBodyBackAsWhatItWas(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(163_400, 80, 0), true, (scene, sequence) -> {
            ServerPlayer player = scene.player();
            ServerLevel level = scene.level();
            HelperDrone drone = drone(scene, Vec3.atCenterOf(scene.seat()).add(-4.0, 2.0, 0.0), player.getUUID(), 4);
            UUID id = drone.getUUID();
            AtomicReference<Vec3> droneAt = new AtomicReference<>();
            AtomicReference<Links.Result> result = new AtomicReference<>();
            AtomicReference<LinkState.Link> before = new AtomicReference<>();
            sequence.thenExecute(() -> {
                        before.set(Links.state(player).link().orElseThrow());
                        droneAt.set(drone.position());
                        player.getInventory().clearContent();
                        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 3));
                        Links.requestHop(player, id, result::set);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(result.get() != null, "the hop to the drone never ran"))
                    .thenExecute(() -> {
                        helper.assertTrue(result.get() == Links.Result.LINKED, "the hop to the drone ended " + result.get());
                        LinkState state = Links.state(player);
                        LinkState.Link link = state.link().orElseThrow();
                        LinkState.Link was = before.get();
                        helper.assertTrue(link.shell().equals(id) && link.flyingADrone() && link.epoch() == 1L, "the link is " + link);
                        helper.assertTrue(link.seat().equals(was.seat()) && link.since() == was.since() && link.from().equals(was.from()) && link.home().equals(was.home()),
                                "the hop changed the main body's side of the link: " + was + " became " + link);
                        helper.assertTrue(level.getEntity(id) == null, "the drone flown is still in the world");
                        // An idle drone may have drifted a little while the list's search found it.
                        helper.assertTrue(player.position().distanceTo(droneAt.get()) < 0.5, "the player is at " + player.position() + ", the drone was at " + droneAt.get());
                        helper.assertTrue(player.getInventory().getItem(0).is(Items.COBBLESTONE) && player.getInventory().getItem(0).getCount() == 4,
                                "slot 0 holds " + player.getInventory().getItem(0) + ", not the drone's 4 cobblestone");
                        helper.assertFalse(player.getInventory().contains(new ItemStack(Items.IRON_INGOT)), "the shell's ingots came along");
                        helper.assertTrue(level.getEntity(scene.first()) instanceof BodyHost left && left.role() == HostRole.SHELL
                                && LinkHopGameTests.ingots(left) == 3, "the shell left is not back in the world with its ingots");
                        helper.assertTrue(state.outbox(scene.first()).filter(outbox -> outbox.drone().isEmpty()).isPresent(), "the shell left is not in the outbox");
                        helper.assertTrue(state.known(id).filter(row -> row.drone() && row.epoch() == 1L && !row.gone()).isPresent(),
                                "the drone's row is not at the new number: " + state.known(id));
                        helper.assertTrue(scene.events().equals(List.of("started", "hopped from " + scene.first())), "reported " + scene.events());
                        player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 6));
                        player.getInventory().setItem(1, new ItemStack(Items.GOLD_INGOT, 2));
                        Vec3 bodyAt = player.position();
                        helper.assertTrue(Links.hop(player, (BodyHost) level.getEntity(scene.first())) == Links.Result.LINKED, "no hop on from the drone body");
                        state = Links.state(player);
                        link = state.link().orElseThrow();
                        helper.assertTrue(link.shell().equals(scene.first()) && !link.flyingADrone() && link.seat().equals(was.seat()) && link.from().equals(was.from()),
                                "the link after the hop on is " + link);
                        helper.assertTrue(level.getEntity(id) instanceof HelperDrone, "the drone is not back in the world");
                        HelperDrone back = (HelperDrone) level.getEntity(id);
                        helper.assertTrue(back.position().distanceTo(bodyAt) < 0.01 && back.linkEpoch() == 1L, "the drone came back at " + back.position()
                                + ", number " + back.linkEpoch());
                        helper.assertTrue(back.carried().is(Items.COBBLESTONE) && back.carried().getCount() == 6, "the drone came back carrying " + back.carried());
                        helper.assertTrue(state.outbox(id).filter(outbox -> outbox.drone().isPresent() && outbox.epoch() == 1L).isPresent(),
                                "the drone left is not in the outbox as a drone: " + state.outbox(id));
                        helper.assertTrue(state.known(id).filter(row -> row.drone() && row.epoch() == 1L && !row.gone() && !row.wrecked()).isPresent(),
                                "the drone left lost its row: " + state.known(id));
                        List<ItemStack> pending = BodySnapshot.load(link.home(), player.registryAccess()).orElseThrow().body().pending();
                        helper.assertTrue(count(pending, Items.GOLD_INGOT) == 2, "the main body in the link does not hold the drone body's other stack: " + pending);
                        helper.assertTrue(player.getInventory().getItem(0).is(Items.IRON_INGOT) && !player.getInventory().contains(new ItemStack(Items.GOLD_INGOT)),
                                "the shell worn holds " + player.getInventory().getItem(0) + " and the gold is " + (player.getInventory().contains(new ItemStack(Items.GOLD_INGOT)) ? "here" : "gone"));
                        helper.assertTrue(scene.events().equals(List.of("started", "hopped from " + scene.first(), "hopped from " + id)), "reported " + scene.events());
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        helper.assertTrue(count(Bodies.data(player).pending(), Items.GOLD_INGOT) + player.getInventory().countItem(Items.GOLD_INGOT) == 2,
                                "the gold did not come home");
                        finish(helper, scene);
                    });
        });
    }

    /**
     * Every link event says whether its body is a drone or a shell (the owner's ideas n1117e-link-event-drone and n1117h-hop-event-drone):
     * a link to a shell, a hop on to a drone and back to the shell, each hop saying which kind it left too, a wake from the shell, then a
     * link straight to the drone and a wake from it.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void eachLinkEventSaysWhetherItsBodyIsADrone(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(165_800, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            ServerLevel level = scene.level();
            List<String> heard = TestEventListeners.LINK_DRONES.getOrDefault(player.getUUID(), List.of());
            helper.assertTrue(heard.equals(List.of("pre shell", "started shell")), "the link to a shell reported " + heard);
            HelperDrone drone = drone(scene, Vec3.atCenterOf(scene.seat()).add(-4.0, 2.0, 0.0), player.getUUID(), 4);
            UUID id = drone.getUUID();
            helper.assertTrue(Links.hop(player, drone) == Links.Result.LINKED, "no hop to the drone");
            helper.assertTrue(Links.hop(player, (BodyHost) level.getEntity(scene.first())) == Links.Result.LINKED, "no hop back to the shell");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake from the shell");
            helper.assertTrue(level.getEntity(id) instanceof HelperDrone, "the drone is not back in the world");
            helper.assertTrue(Links.link(player, (HelperDrone) level.getEntity(id)) == Links.Result.LINKED, "no link to the drone");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake from the drone");
            heard = TestEventListeners.LINK_DRONES.getOrDefault(player.getUUID(), List.of());
            helper.assertTrue(heard.equals(List.of("pre shell", "started shell", "pre drone", "hopped drone from shell", "pre shell", "hopped shell from drone",
                    "ended shell", "pre drone", "started drone", "ended drone")), "reported " + heard);
            TestEventListeners.LINK_DRONES.remove(player.getUUID());
            finish(helper, scene);
        }));
    }

    /**
     * A hop to a drone someone else owns is refused. A failure partway through a hop from a drone body is undone: the player stays in it
     * where they were, with its stack, no copy of the drone stands in the world or the outbox, the shell is untouched, and nothing more
     * is reported. The hop can then be made.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopToAnotherOnesDroneIsRefusedAndAFailedHopFromADroneIsUndone(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(163_800, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            ServerLevel level = scene.level();
            HelperDrone stranger = drone(scene, Vec3.atCenterOf(scene.seat()).add(4.0, 2.0, 4.0), new UUID(0x51L, 0x7AL), 1);
            helper.assertTrue(Links.hop(player, stranger) == Links.Result.NOT_YOURS, "a hop to another one's drone was not refused as not yours");
            HelperDrone drone = drone(scene, Vec3.atCenterOf(scene.seat()).add(-4.0, 2.0, 0.0), player.getUUID(), 4);
            UUID id = drone.getUUID();
            helper.assertTrue(Links.hop(player, drone) == Links.Result.LINKED, "no hop to the drone");
            Vec3 at = player.position();
            LinkState before = Links.state(player);
            player.addTag(TestEventListeners.THROW_ON_BODY_CHANGE);
            helper.assertTrue(Links.hop(player, (BodyHost) level.getEntity(scene.first())) == Links.Result.FAILED, "the failure was not reported");
            LinkState state = Links.state(player);
            // The drone's row too: the list is put back whole, the drone flown at its number.
            helper.assertTrue(state.equals(before), "the link and list are not as they were: " + before + " became " + state);
            helper.assertTrue(state.link().filter(link -> link.shell().equals(id) && link.flyingADrone()).isPresent(), "the link moved: " + state.link());
            helper.assertTrue(level.getEntity(id) == null, "a copy of the drone is in the world while the player flies it");
            helper.assertTrue(state.outbox(id).isEmpty(), "the drone is left in the outbox");
            helper.assertTrue(level.getEntity(scene.first()) instanceof BodyHost shell && !shell.isRemoved(), "the shell was taken");
            helper.assertTrue(player.position().distanceTo(at) < 0.01, "the player did not stay: " + player.position());
            helper.assertTrue(player.getInventory().getItem(0).is(Items.COBBLESTONE) && player.getInventory().getItem(0).getCount() == 4,
                    "slot 0 holds " + player.getInventory().getItem(0));
            helper.assertTrue(scene.events().equals(List.of("started", "hopped from " + scene.first())), "reported " + scene.events());
            helper.assertTrue(Links.hop(player, (BodyHost) level.getEntity(scene.first())) == Links.Result.LINKED, "the hop cannot be made after");
            helper.assertTrue(level.getEntity(id) instanceof HelperDrone back && back.carried().getCount() == 4, "the drone is not back with its stack");
            finish(helper, scene);
        }));
    }

    /**
     * From a drone body, a main body in the link that can't be read (n1117h-stuck-drone-body): a hop on to another drone is refused
     * before anything changes, as the wake is, since a drone body has no room for what else it holds: the player stays in the drone body
     * where they were, with both its stacks, no copy of the drone stands in the world, the link and list are as they were, and nothing is
     * reported. A hop to a shell goes, and the drone body's second stack rides into the shell, as its pending items; the drone is back
     * with its own stack, the main body's tag is kept as it was, and the wake is still refused.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopFromADroneWithAnUnreadableMainBodyTakesItsThingsIntoTheShell(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(164_600, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            ServerLevel level = scene.level();
            HelperDrone drone = drone(scene, Vec3.atCenterOf(scene.seat()).add(-4.0, 2.0, 0.0), player.getUUID(), 4);
            HelperDrone other = drone(scene, Vec3.atCenterOf(scene.seat()).add(-4.0, 2.0, 3.0), player.getUUID(), 3);
            UUID id = drone.getUUID();
            helper.assertTrue(Links.hop(player, drone) == Links.Result.LINKED, "no hop to the drone");
            player.getInventory().setItem(1, new ItemStack(Items.GOLD_INGOT, 2));
            // A gone mod's item waiting in the drone body: it rides into the shell as saved (extensibility rule 9).
            CompoundTag gone = UnreadReadout.unreadableItem(false);
            Bodies.store(player, Bodies.data(player).plusUnreadPending(List.of(gone)));
            LinkState good = Links.state(player);
            LinkState.Link link = good.link().orElseThrow();
            CompoundTag damaged = link.home().copy();
            damaged.remove("body");
            CompoundTag kept = damaged.copy();
            LinkState broken = good.withLink(new LinkState.Link(link.shell(), link.epoch(), damaged, link.from(), link.seat(), link.since(), link.shielded(),
                    link.seatEnd(), link.drone()));
            player.setData(ModAttachments.LINK, broken);
            java.util.Map<String, Integer> homeHolds = ItemCensus.inLink(player).counts();
            Vec3 at = player.position();
            List<String> heard = List.copyOf(scene.events());
            helper.assertTrue(Links.hop(player, other) == Links.Result.HOME_UNREADABLE,
                    "a hop from a drone body with a main body that can't be read, on to another drone, was not refused");
            helper.assertTrue(Links.state(player).equals(broken), "the link or list changed: " + Links.state(player));
            helper.assertTrue(level.getEntity(id) == null && !other.isRemoved(), "a copy of the drone is in the world while the player flies it, or the other was taken");
            helper.assertTrue(player.position().distanceTo(at) < 0.01, "the player moved: " + player.position());
            helper.assertTrue(player.getInventory().getItem(0).is(Items.COBBLESTONE) && player.getInventory().getItem(0).getCount() == 4
                    && player.getInventory().countItem(Items.GOLD_INGOT) == 2, "the drone body holds " + player.getInventory().getItem(0) + " and "
                    + player.getInventory().countItem(Items.GOLD_INGOT) + " gold");
            helper.assertTrue(scene.events().equals(heard), "reported " + scene.events());

            UUID shell = scene.first();
            helper.assertTrue(Links.hop(player, (BodyHost) level.getEntity(shell)) == Links.Result.LINKED,
                    "a hop to a shell from a drone body with a main body that can't be read was refused: the player is stuck");
            LinkState.Link now = Links.state(player).link().orElseThrow();
            helper.assertTrue(now.shell().equals(shell) && !now.flyingADrone() && now.home().equals(kept),
                    "the link is not to the shell with the main body's tag kept as it was: " + now);
            helper.assertTrue(ItemCensus.inLink(player).counts().equals(homeHolds),
                    "the main body that can't be read gained or lost things: " + homeHolds + " before, " + ItemCensus.inLink(player).counts() + " after");
            List<net.minecraft.nbt.Tag> unread = Bodies.data(player).unread().pending();
            helper.assertTrue(unread.size() == 1 && unread.get(0).equals(gone), "the gone mod's item did not ride into the shell once, as saved: " + unread);
            int gold = count(Bodies.data(player).pending(), Items.GOLD_INGOT) + player.getInventory().countItem(Items.GOLD_INGOT);
            helper.assertTrue(gold == 2 && player.getInventory().countItem(Items.COBBLESTONE) == 0,
                    "the shell does not hold the drone body's second stack, or holds its own: " + gold + " gold, " + Bodies.data(player).pending());
            helper.assertTrue(level.getEntity(id) instanceof HelperDrone back && back.carried().getCount() == 4, "the drone is not back with its stack: " + level.getEntity(id));
            helper.assertTrue(Links.wake(player) == Links.Result.HOME_UNREADABLE, "woke into a main body nobody can read");
            finish(helper, scene);
        }));
    }

    /**
     * A drone carrying what can't be read (a gone mod's item) has no slot in a body to put it in, so it stays a drone (the owner's idea
     * n1117e-drone-results): a hop to it and a link to it are each refused with that reason, not "not a shell", and nothing changes.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDroneCarryingWhatCannotBeReadStaysADrone(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(165_400, 80, 0), true, (scene, sequence) -> sequence.thenExecute(() -> {
            ServerPlayer player = scene.player();
            HelperDrone drone = drone(scene, Vec3.atCenterOf(scene.seat()).add(-4.0, 2.0, 0.0), player.getUUID(), 4);
            CompoundTag saved = drone.saveWithoutId(new CompoundTag());
            saved.put("carried", com.voidreclaimer.debug.UnreadReadout.unreadableItem(false));
            drone.load(saved);
            helper.assertTrue(drone.unreadCargo().isPresent(), "the drone's stack can be read, so the test shows nothing");
            LinkState before = Links.state(player);
            Links.Result hop = Links.hop(player, drone);
            helper.assertTrue(hop == Links.Result.CARGO_UNREADABLE, "a hop to the drone ended " + hop);
            helper.assertTrue(Links.state(player).equals(before) && !drone.isRemoved(), "the refused hop changed the link, or took the drone");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            Links.Result link = Links.link(player, drone);
            helper.assertTrue(link == Links.Result.CARGO_UNREADABLE, "a link to the drone ended " + link);
            helper.assertTrue(!Links.state(player).linked() && !drone.isRemoved(), "the refused link was made, or took the drone");
            finish(helper, scene);
        }));
    }

    private static final UUID RESTART_PLAYER = new UUID(0x7E57L, 0xD20E4L);
    private static final BlockPos RESTART_SPOT = new BlockPos(164_200, 80, 0);

    /**
     * A drone and a shell on disk for real; a link from a seat at a station to the drone, a hop from it to the shell, and a crash: the
     * drone put back has not reached the disk, and the old copies of both stand there.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aHopFromADroneOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, RESTART_SPOT.getX() + 0.5, RESTART_SPOT.getY() + 2, RESTART_SPOT.getZ() + 0.5, 0f, 0f);
            space.setBlock(RESTART_SPOT.east(2), ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            space.setBlock(RESTART_SPOT, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            UplinkSeatBlockEntity seat = (UplinkSeatBlockEntity) space.getBlockEntity(RESTART_SPOT);
            HelperDrone drone = HelperDrone.spawn(space, player.position().add(-4.0, 0.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL,
                    Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), player.getUUID());
            space.save(null, true, false);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(space.getData(ModAttachments.STATIONS).seatShare(player.position(), Config.STATION_RANGE.get()) > 0.0,
                            "the Station Core was never listed"))
                    .thenExecute(() -> seat.connect(player, drone.getUUID()))
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().filter(LinkState.Link::flyingADrone).isPresent(), "no link to the drone from the seat"))
                    .thenExecute(() -> {
                        // Something besides its stack, which goes into the main body in the link.
                        player.getInventory().setItem(1, new ItemStack(Items.GOLD_INGOT, 2));
                        helper.assertTrue(Links.hop(player, shell) == Links.Result.LINKED, "no hop from the drone to the shell");
                        RestartTests.crash();
                    });
        });
    }

    /**
     * After the crash the player is in the shell, holding nothing of the drone body's; its old copy has gone, and the drone stands once,
     * made again at the link's number with its stack, wherever its copy came from. The drone body's other stack is in the main body in the
     * link, and comes home once with the wake, which puts the shell back.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aHopFromADroneOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
        LinkState.Link link = Links.state(player).link().orElse(null);
        helper.assertTrue(link != null && !link.flyingADrone(), "the player file came back without the shell's link: " + link);
        LinkState.Outbox outbox = Links.state(player).outboxes().stream().filter(found -> found.drone().isPresent()).findFirst().orElse(null);
        helper.assertTrue(outbox != null, "the player file came back without the drone's outbox");
        UUID drone = outbox.shell();
        List<ItemStack> inHome = link == null ? List.of() : BodySnapshot.load(link.home(), player.registryAccess()).map(body -> body.body().pending()).orElse(List.of());
        helper.assertTrue(count(inHome, Items.GOLD_INGOT) == 2, "the main body in the link does not hold the drone body's other stack: " + inHome);
        helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 0 && player.getInventory().countItem(Items.COBBLESTONE) == 0,
                "the shell holds the drone body's things: " + player.getInventory().items);
        AABB around = new AABB(RESTART_SPOT).inflate(32.0);
        // The drone is made again from its outbox once its chunk's entities load (Outboxes looks every 20 ticks), and each old copy
        // removes itself at its own next check, once a second (BodyHost, DroneRows): wait for those, not a set number of ticks. The
        // drone's old copy has the same id, so only the link's number tells the one made again; the full CI of 2026-11-19 failed
        // 10 ticks in, when the old copy passed for it and the shell's old copy had not had its check yet.
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntitiesOfClass(HelperDrone.class, around).stream()
                                .anyMatch(found -> found.getUUID().equals(drone) && found.linkEpoch() == 1L),
                        "the drone was never made again at the link's number"))
                .thenWaitUntil(() -> helper.assertTrue(space.getEntitiesOfClass(BodyHost.class, around).stream().noneMatch(host -> host.getUUID().equals(link.shell())),
                        "the shell's old copy is still there beside the link"))
                .thenIdle(5)
                .thenExecute(() -> {
                    List<HelperDrone> drones = space.getEntitiesOfClass(HelperDrone.class, around);
                    helper.assertTrue(drones.size() == 1 && drones.get(0).getUUID().equals(drone), "there are " + drones.size() + " drones, not the one put back");
                    HelperDrone back = drones.get(0);
                    helper.assertTrue(back.linkEpoch() == 1L && back.carried().is(Items.COBBLESTONE) && back.carried().getCount() == 5,
                            "the drone came back at number " + back.linkEpoch() + " carrying " + back.carried());
                    helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                    helper.assertTrue(space.getEntity(link.shell()) instanceof BodyHost, "the wake did not put the shell back");
                    int gold = count(Bodies.data(player).pending(), Items.GOLD_INGOT) + player.getInventory().countItem(Items.GOLD_INGOT);
                    helper.assertTrue(gold == 2, "the main body came home with " + gold + " gold, not the drone body's 2");
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    space.removeBlock(RESTART_SPOT, false);
                    space.removeBlock(RESTART_SPOT.east(2), false);
                    space.getEntitiesOfClass(HelperDrone.class, around).forEach(Entity::discard);
                    space.getEntitiesOfClass(BodyHost.class, around).forEach(Entity::discard);
                    space.getEntitiesOfClass(ItemEntity.class, around).forEach(Entity::discard);
                    TestPlayers.remove(player);
                    helper.succeed();
                }));
    }

    private static final UUID STUCK_PLAYER = new UUID(0x7E57L, 0xD20E5L);
    private static final BlockPos STUCK_SPOT = new BlockPos(166_200, 80, 0);

    /**
     * n1117h-stuck-drone-body across a crash: a drone and a shell on disk for real; a link from a seat at a station to the drone, its main
     * body's tag damaged, a hop from it to the shell, which the drone body's second stack rides into, and a crash: the drone put back has
     * not reached the disk, and the old copies of both stand there.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aStuckDroneBodysThingsOutliveACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, STUCK_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, STUCK_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, STUCK_SPOT.getX() + 0.5, STUCK_SPOT.getY() + 2, STUCK_SPOT.getZ() + 0.5, 0f, 0f);
            // The main body's own things, which stay in it, readable or not.
            player.getInventory().clearContent();
            player.getInventory().setItem(3, new ItemStack(Items.IRON_INGOT, 3));
            space.setBlock(STUCK_SPOT.east(2), ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            space.setBlock(STUCK_SPOT, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            UplinkSeatBlockEntity seat = (UplinkSeatBlockEntity) space.getBlockEntity(STUCK_SPOT);
            HelperDrone drone = HelperDrone.spawn(space, player.position().add(-4.0, 0.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL,
                    Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), player.getUUID());
            space.save(null, true, false);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(space.getData(ModAttachments.STATIONS).seatShare(player.position(), Config.STATION_RANGE.get()) > 0.0,
                            "the Station Core was never listed"))
                    .thenExecute(() -> seat.connect(player, drone.getUUID()))
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().filter(LinkState.Link::flyingADrone).isPresent(), "no link to the drone from the seat"))
                    .thenExecute(() -> {
                        player.getInventory().setItem(1, new ItemStack(Items.GOLD_INGOT, 2));
                        Bodies.store(player, Bodies.data(player).plusUnreadPending(List.of(UnreadReadout.unreadableItem(false))));
                        LinkState good = Links.state(player);
                        LinkState.Link link = good.link().orElseThrow();
                        CompoundTag damaged = link.home().copy();
                        damaged.remove("body");
                        player.setData(ModAttachments.LINK, good.withLink(new LinkState.Link(link.shell(), link.epoch(), damaged, link.from(), link.seat(),
                                link.since(), link.shielded(), link.seatEnd(), link.drone())));
                        helper.assertTrue(Links.hop(player, shell) == Links.Result.LINKED, "no hop from the stuck drone body to the shell");
                        RestartTests.crash();
                    });
        });
    }

    /**
     * After the crash the player is in the shell, which holds the drone body's second stack once, and the main body's tag is still the
     * damaged one, so the wake is refused; the shell's old copy has gone, and the drone stands once, made again at the link's number with
     * its own stack.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aStuckDroneBodysThingsOutliveACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, STUCK_PLAYER);
        LinkState.Link link = Links.state(player).link().orElse(null);
        helper.assertTrue(link != null && !link.flyingADrone(), "the player file came back without the shell's link: " + link);
        helper.assertTrue(!link.home().isEmpty() && !link.home().contains("body") && BodySnapshot.load(link.home(), player.registryAccess()).isEmpty(),
                "the main body's damaged tag was not kept as it was: " + link.home().getAllKeys());
        LinkState.Outbox outbox = Links.state(player).outboxes().stream().filter(found -> found.drone().isPresent()).findFirst().orElse(null);
        helper.assertTrue(outbox != null, "the player file came back without the drone's outbox");
        UUID drone = outbox.shell();
        int gold = count(Bodies.data(player).pending(), Items.GOLD_INGOT) + player.getInventory().countItem(Items.GOLD_INGOT);
        helper.assertTrue(gold == 2 && player.getInventory().countItem(Items.COBBLESTONE) == 0,
                "the shell holds " + gold + " of the drone body's 2 gold, or its stack: " + player.getInventory().items + ", " + Bodies.data(player).pending());
        List<net.minecraft.nbt.Tag> unread = Bodies.data(player).unread().pending();
        helper.assertTrue(unread.size() == 1 && unread.get(0).equals(UnreadReadout.unreadableItem(false)),
                "the gone mod's item did not come back in the shell once, as saved: " + unread);
        java.util.Map<String, Integer> home = ItemCensus.inLink(player).counts();
        helper.assertTrue(home.getOrDefault("minecraft:iron_ingot", 0) == 3 && home.getOrDefault("minecraft:gold_ingot", 0) == 0,
                "the main body that can't be read holds " + home + ", not its own 3 iron and none of the drone body's gold");
        AABB around = new AABB(STUCK_SPOT).inflate(32.0);
        // As in aHopFromADroneOutlivesACrashAfterRestart: wait for the drone made again and for the shell's old copy to go.
        TestAreas.inEntityTickingArea(helper, space, STUCK_SPOT, 1, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntitiesOfClass(HelperDrone.class, around).stream()
                                .anyMatch(found -> found.getUUID().equals(drone) && found.linkEpoch() == 1L),
                        "the drone was never made again at the link's number"))
                .thenWaitUntil(() -> helper.assertTrue(space.getEntitiesOfClass(BodyHost.class, around).stream().noneMatch(host -> host.getUUID().equals(link.shell())),
                        "the shell's old copy is still there beside the link"))
                .thenIdle(5)
                .thenExecute(() -> {
                    List<HelperDrone> drones = space.getEntitiesOfClass(HelperDrone.class, around);
                    helper.assertTrue(drones.size() == 1 && drones.get(0).getUUID().equals(drone), "there are " + drones.size() + " drones, not the one put back");
                    HelperDrone back = drones.get(0);
                    helper.assertTrue(back.linkEpoch() == 1L && back.carried().is(Items.COBBLESTONE) && back.carried().getCount() == 5,
                            "the drone came back at number " + back.linkEpoch() + " carrying " + back.carried());
                    helper.assertTrue(Links.wake(player) == Links.Result.HOME_UNREADABLE, "woke into a main body nobody can read");
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    space.removeBlock(STUCK_SPOT, false);
                    space.removeBlock(STUCK_SPOT.east(2), false);
                    space.getEntitiesOfClass(HelperDrone.class, around).forEach(Entity::discard);
                    space.getEntitiesOfClass(BodyHost.class, around).forEach(Entity::discard);
                    space.getEntitiesOfClass(ItemEntity.class, around).forEach(Entity::discard);
                    TestPlayers.remove(player);
                    helper.succeed();
                }));
    }
}
