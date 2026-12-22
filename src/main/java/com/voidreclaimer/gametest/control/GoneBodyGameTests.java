package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Docks;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A body whose chassis has left the game, with its mod or datapack ({@code link.GoneBodies}): its player goes on in a new starter Drone, and
 * the body stays parked beside them, whole and as it was saved. Here it is the Ship's (the Frigate, gone since 2026-12-22), its core named
 * {@code void_reclaimer:ship}, with its pieces known to the game or gone too.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GoneBodyGameTests {
    /** An inventory slot the Drone does not open. */
    private static final int FAR_SLOT = 20;

    private GoneBodyGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyWhoseChassisIsGoneStillLoads(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_715_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            for (boolean known : new boolean[] {true, false}) {
                String what = known ? "the pieces known" : "the pieces gone too";
                ServerPlayer player = player(helper, origin);
                try {
                    CompoundTag saved = goneShip(known);
                    BodyData body = read(helper, saved);
                    helper.assertTrue(body.sections().size() == (known ? 2 : 0) && body.unread().sections().size() == (known ? 0 : 2),
                            what + ": read " + body.sections() + ", kept " + body.unread());
                    player.setData(ModAttachments.BODY, body);
                    player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 3));
                    player.getInventory().setItem(FAR_SLOT, new ItemStack(Items.COBBLESTONE, 5));
                    var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
                    login(player);
                    player.doTick();
                    assertFlies(helper, player, what);
                    helper.assertTrue(chatKeys(chat).equals(List.of("message.void_reclaimer.link.body_unreadable")), what + ": was told " + chatKeys(chat));
                    assertParkedWhole(helper, player, saved, what);
                    helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 3 && player.getInventory().countItem(Items.COBBLESTONE) == 0
                            && hosts(player).get(0).items().size() == 1, what + ": the far rows did not stay with the body: " + hosts(player).get(0).items());
                    login(player);
                    player.doTick();
                    helper.assertTrue(hosts(player).size() == 1 && chatKeys(chat).size() == 1, what + ": a second login left " + hosts(player).size() + " bodies");
                } finally {
                    remove(player);
                }
            }
            helper.succeed();
        });
    }

    /** A main body that went while its player was away in a shell: the wake finds it, and they go on in a Drone beside it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWakeIntoABodyWhoseChassisIsGoneGoesOnInADrone(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_715_000, 80, 200);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = player(helper, origin);
            try {
                CompoundTag saved = goneShip(false);
                player.setData(ModAttachments.BODY, read(helper, saved));
                BodyHost shell = droneShell(player);
                helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                assertFlies(helper, player, "after the wake");
                // The shell woken from goes back in the world too.
                shellNamed(player, shell).discard();
                assertParkedWhole(helper, player, saved, "after the wake");
            } finally {
                remove(player);
            }
            helper.succeed();
        });
    }

    /** A frame that went with a body docked in it: the docked body is undocked, and the frame left whole. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFrameWhoseChassisIsGoneLetsItsDockedBodyGo(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_715_000, 80, 400);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = player(helper, origin);
            try {
                CompoundTag saved = goneShip(true);
                BodyData mech = Bodies.preset(BuiltinBodies.MECH);
                player.setData(ModAttachments.BODY, read(helper, saved).withDocked(mech));
                var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
                login(player);
                player.doTick();
                helper.assertTrue(Bodies.data(player).equals(mech), "the docked Mech is not worn: " + Bodies.data(player));
                assertFlies(helper, player, "undocked");
                helper.assertTrue(chatKeys(chat).equals(List.of("message.void_reclaimer.link.frame_unreadable")), "was told " + chatKeys(chat));
                assertParkedWhole(helper, player, saved, "undocked");
            } finally {
                remove(player);
            }
            helper.succeed();
        });
    }

    /** A docked body that went: undocked from a frame that did not, it is left as the frame is, and the player goes on in a Drone. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDockedBodyWhoseChassisIsGoneIsLeftAtTheUndock(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_715_000, 80, 1_000);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = player(helper, origin);
            try {
                CompoundTag saved = goneShip(false);
                BodyData frame = Bodies.preset(BuiltinBodies.COLOSSUS);
                Bodies.store(player, frame.withDocked(read(helper, saved)));
                helper.assertTrue(Docks.undock(player) == Links.Result.UNDOCKED, "no undock");
                assertFlies(helper, player, "undocked");
                List<BodyHost> frames = hosts(player).stream().filter(host -> Bodies.data(host).equals(frame)).toList();
                helper.assertTrue(frames.size() == 1, "the frame is not parked as it was: " + hosts(player));
                frames.get(0).discard();
                assertParkedWhole(helper, player, saved, "undocked");
            } finally {
                remove(player);
            }
            helper.succeed();
        });
    }

    /** A shell whose chassis is gone takes no link, and one flown as it went is left at the next login, whole. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellWhoseChassisIsGoneIsLeftWhereItIs(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_715_000, 80, 600);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = player(helper, origin);
            CompoundTag saved = goneShip(true);
            BodyData mech = Bodies.preset(BuiltinBodies.MECH);
            Bodies.store(player, mech);
            BodyHost gone = BodyHost.spawn(player.serverLevel(), player.position().add(0.0, 0.0, 8.0), HostRole.SHELL, read(helper, saved), player.getUUID());
            helper.assertTrue(Links.link(player, gone) == Links.Result.BODY_UNREADABLE, "linked to a shell nobody can read");
            helper.assertTrue(Bodies.data(player).equals(mech) && !gone.isRemoved(), "the refused link moved a body");
            BodyHost shell = droneShell(player);
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            gone.discard();
            // The body flown goes while its player is away from the game.
            player.setData(ModAttachments.BODY, read(helper, saved));
            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            login(player);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "still in the shell"))
                    .thenExecute(() -> {
                        helper.assertTrue(Bodies.data(player).equals(mech), "the main body is not worn: " + Bodies.data(player));
                        helper.assertTrue(chatKeys(chat).equals(List.of("message.void_reclaimer.link.shell_unreadable")), "was told " + chatKeys(chat));
                        assertParkedWhole(helper, player, saved, "the shell left");
                        remove(player);
                    })
                    .thenSucceed();
        });
    }

    /** Nor a hop from a station's seat: the player stays in the shell they are in. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellWhoseChassisIsGoneTakesNoHop(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(1_715_000, 80, 800), true, (scene, sequence) -> sequence.thenExecute(() -> {
            scene.nextShell().setData(ModAttachments.BODY, read(helper, goneShip(true)));
            LinkState before = Links.state(scene.player());
            helper.assertTrue(Links.hop(scene.player(), scene.nextShell()) == Links.Result.BODY_UNREADABLE, "hopped to a shell nobody can read");
            helper.assertTrue(Links.state(scene.player()).link().equals(before.link()) && !scene.nextShell().isRemoved(), "the refused hop moved a body");
            scene.finish(helper);
        }));
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos origin) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        hosts(player).forEach(Entity::discard);
        player.getInventory().clearContent();
        return player;
    }

    private static void remove(ServerPlayer player) {
        hosts(player).forEach(Entity::discard);
        player.getInventory().clearContent();
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
    }

    private static void login(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    }

    private static BodyHost droneShell(ServerPlayer player) {
        return BodyHost.spawn(player.serverLevel(), player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
    }

    private static Entity shellNamed(ServerPlayer player, BodyHost shell) {
        return player.serverLevel().getEntity(shell.getUUID());
    }

    private static List<BodyHost> hosts(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(BodyHost.class, new AABB(player.blockPosition()).inflate(16.0), host -> !host.isRemoved());
    }

    /** What makes a body one to play on in: it moves, it has power, and it is alive. */
    private static void assertFlies(GameTestHelper helper, ServerPlayer player, String what) {
        var flight = Bodies.stats(player).flight();
        helper.assertTrue(flight.maxSpeed() > 0.0 && flight.thrust() / flight.mass() > 0.0, what + ": it can't fly: " + flight);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        helper.assertTrue(energy.energy() > 0f && player.isAlive() && player.getHealth() > 1f, what + ": energy " + energy + ", health " + player.getHealth());
    }

    /** The one body beside {@code player} holds every piece and module of {@code saved}, in its place, and none of them is anywhere else. */
    private static void assertParkedWhole(GameTestHelper helper, ServerPlayer player, CompoundTag saved, String what) {
        List<BodyHost> parked = hosts(player);
        helper.assertTrue(parked.size() == 1, what + ": " + parked.size() + " bodies are parked, not 1");
        BodyHost host = parked.get(0);
        helper.assertTrue(host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()), what + ": it is no shell of the player's");
        helper.assertTrue(Links.state(player).known(host.getUUID()).isPresent(), what + ": it is not on the player's list");
        CompoundTag kept = (CompoundTag) BodyData.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, player.registryAccess()), Bodies.data(host)).getOrThrow();
        for (String list : List.of("sections", "modules")) {
            helper.assertTrue(kept.getList(list, Tag.TAG_COMPOUND).equals(saved.getList(list, Tag.TAG_COMPOUND)), what + ": its " + list + " are not as saved: " + kept);
        }
        helper.assertTrue(player.getInventory().countItem(ModItems.CORE_MK3.get()) == 0 && player.getInventory().countItem(Items.IRON_BLOCK) == 0
                && Bodies.data(player).pending().isEmpty(), what + ": a piece came to the player too");
        List<ItemEntity> loose = player.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(16.0));
        helper.assertTrue(loose.isEmpty(), what + ": let go in space: " + loose);
    }

    /** The keys of the link's chat lines, oldest first. */
    private static List<String> chatKeys(List<Packet<?>> said) {
        return said.stream().filter(packet -> packet instanceof ClientboundSystemChatPacket chat && !chat.overlay())
                .map(packet -> ((ClientboundSystemChatPacket) packet).content().getContents() instanceof TranslatableContents words ? words.getKey() : "?")
                .filter(key -> key.startsWith("message.void_reclaimer.link."))
                .toList();
    }

    private static BodyData read(GameTestHelper helper, CompoundTag saved) {
        return BodyData.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess()), saved).getOrThrow();
    }

    /**
     * A Ship as it was saved: a keel and a bow, and a Mk III core in the keel. With {@code known} the two are items the game has, the keel's
     * naming the gone chassis; else they are the items that went with it.
     */
    private static CompoundTag goneShip(boolean known) {
        ListTag sections = new ListTag();
        for (String socket : List.of("keel", "bow")) {
            CompoundTag piece = item(known ? "minecraft:iron_block" : "void_reclaimer:ship_" + socket);
            if (known) {
                CompoundTag section = new CompoundTag();
                section.putString("socket_type", "void_reclaimer:" + socket);
                section.putInt("tier", 3);
                section.putFloat("mass", 2f);
                if (socket.equals("keel")) {
                    CompoundTag mounts = new CompoundTag();
                    mounts.putInt("core", 1);
                    section.put("mounts", mounts);
                    section.putFloat("mass_budget", 11f);
                    section.putFloat("max_health", 14f);
                    section.putString("chassis", "void_reclaimer:ship");
                }
                CompoundTag components = new CompoundTag();
                components.put("void_reclaimer:section", section);
                piece.put("components", components);
            }
            CompoundTag entry = new CompoundTag();
            entry.putString("socket", socket);
            entry.put("item", piece);
            sections.add(entry);
        }
        CompoundTag mount = new CompoundTag();
        mount.putString("socket", "keel");
        mount.putString("kind", "core");
        mount.putInt("index", 0);
        CompoundTag core = new CompoundTag();
        core.put("mount", mount);
        core.put("item", item("void_reclaimer:core_mk3"));
        CompoundTag body = new CompoundTag();
        body.putString("core_socket", "keel");
        body.put("sections", sections);
        ListTag modules = new ListTag();
        modules.add(core);
        body.put("modules", modules);
        return body;
    }

    private static CompoundTag item(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putInt("count", 1);
        return tag;
    }
}
