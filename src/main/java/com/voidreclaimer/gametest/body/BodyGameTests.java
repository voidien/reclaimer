package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The modular body: sections and modules, install rules, another frame's core section, a chassis that is gone, inventory lock, Expansion. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BodyGameTests {
    private static final BodyData.Mount HULL_STORAGE = new BodyData.Mount("hull", ModuleKind.STORAGE, 0);
    private static final BodyData.Mount HULL_CORE = new BodyData.Mount("hull", ModuleKind.CORE, 0);

    private BodyGameTests() {}

    @GameTest(template = "empty")
    public static void theRemoveCommandTakesOffASectionOrOneModule(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        Bodies.store(player, Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE));
        var commands = player.server.getCommands();
        var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
        BodyData.Mount thruster = new BodyData.Mount("rotor_front_left", ModuleKind.THRUSTER, 0);
        helper.assertFalse(Bodies.data(player).module(thruster).isEmpty(), "the preset has no thruster there, so this proves nothing");
        commands.performPrefixedCommand(source, "void_reclaimer body remove @s rotor_front_left no_such_kind 0");
        helper.assertFalse(Bodies.data(player).module(thruster).isEmpty(), "an unknown kind took something off");
        commands.performPrefixedCommand(source, "void_reclaimer body remove @s rotor_front_left thruster 0");
        helper.assertTrue(Bodies.data(player).module(thruster).isEmpty(), "the module stayed on");
        helper.assertFalse(Bodies.data(player).section("rotor_front_left").isEmpty(), "the section went with the module");
        commands.performPrefixedCommand(source, "void_reclaimer body remove @s rotor_front_left");
        helper.assertTrue(Bodies.data(player).section("rotor_front_left").isEmpty(), "the section stayed on");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * {@code body fit <player> <module> <socket> <index>} (p1116-debug-batch): with a Signal Mapper fitted by the plain form on the first
     * sensor mount, a Storm Scanner named into the second goes there and leaves the Mapper on, which the plain form cannot (it takes the
     * first mount that takes it, replacing the Mapper); a mount the body has not got changes nothing; a module named with components
     * ({@code gravimeter[void_reclaimer:orbital_computer={}]}) is fitted carrying them.
     */
    @GameTest(template = "empty")
    public static void theFitCommandPutsAModuleInANamedMount(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 64_500.5, 80, 0.5);
        try {
            BodyData body = null;
            List<BodyData.Mount> sensors = List.of();
            for (var chassis : List.of(com.voidreclaimer.body.BuiltinBodies.MECH, TestBodies.FREIGHTER, TestBodies.SKIFF)) {
                TestBodies.wear(helper, player, chassis);
                sensors = Bodies.view(player).mounts().stream().filter(mount -> mount.kind() == ModuleKind.SENSOR).toList();
                if (sensors.size() >= 2) {
                    body = Bodies.data(player);
                    break;
                }
            }
            helper.assertTrue(body != null, "no body has two sensor mounts, so this proves nothing");
            var commands = player.server.getCommands();
            var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
            commands.performPrefixedCommand(source, "void_reclaimer body fit @s void_reclaimer:signal_mapper");
            BodyData fitted = Bodies.data(player);
            BodyData.Mount first = sensors.stream().filter(mount -> fitted.module(mount).is(com.voidreclaimer.registry.ModItems.SIGNAL_MAPPER.get()))
                    .findFirst().orElse(null);
            helper.assertTrue(first != null, "the plain form fitted no Signal Mapper: " + fitted.modules());
            BodyData.Mount second = sensors.stream().filter(mount -> !mount.equals(first)).findFirst().orElseThrow();
            commands.performPrefixedCommand(source, "void_reclaimer body fit @s void_reclaimer:storm_scanner " + second.socket() + " " + second.index());
            helper.assertTrue(Bodies.data(player).module(second).is(com.voidreclaimer.registry.ModItems.STORM_SCANNER.get())
                            && Bodies.data(player).module(first).is(com.voidreclaimer.registry.ModItems.SIGNAL_MAPPER.get()),
                    "the named form did not put the Scanner on " + second + " beside the Mapper: " + Bodies.data(player).modules());
            String before = fittedItems(Bodies.data(player));
            commands.performPrefixedCommand(source, "void_reclaimer body fit @s void_reclaimer:storm_scanner no_such_socket 0");
            helper.assertTrue(fittedItems(Bodies.data(player)).equals(before), "a mount the body has not got changed it: " + fittedItems(Bodies.data(player)));
            helper.assertFalse(com.voidreclaimer.blackhole.OrbitalComputer.fitted(player), "the Orbital Computer was fitted before it was asked for");
            commands.performPrefixedCommand(source, "void_reclaimer body fit @s void_reclaimer:gravimeter[void_reclaimer:orbital_computer={}]");
            helper.assertTrue(com.voidreclaimer.blackhole.OrbitalComputer.fitted(player),
                    "a Gravimeter named with its upgrade's component was not fitted carrying it: " + Bodies.data(player).modules());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Each mount's module as its item id, in a fixed order, to compare two bodies by. */
    private static String fittedItems(BodyData body) {
        return body.modules().entrySet().stream()
                .map(entry -> entry.getKey() + "=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entry.getValue().getItem()))
                .sorted().toList().toString();
    }

    private static int put(ServerPlayer player, int slot, ItemStack stack) {
        player.getInventory().items.set(slot, stack);
        return slot;
    }

    @GameTest(template = "empty")
    public static void starterBodyIsAppliedOnJoin(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 61_000.5, 80, 0.5);
        try {
            Bodies.apply(player);
            helper.assertTrue(Bodies.view(player).missing().isEmpty(), "starter drone has empty sockets");
            helper.assertTrue(Bodies.data(player).sections().size() == 7, "starter drone sections");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.SCALE) - 0.4) < 1e-6, "not drone scale");
            helper.assertTrue(player.getMaxHealth() == 12f, "drone health " + player.getMaxHealth());
            helper.assertTrue(player.getData(ModAttachments.ENERGY).capacity() == 100f, "energy capacity");
            helper.assertTrue(Bodies.stats(player).inventorySlots() == 18, "starter inventory");
            FlightStats flight = Handling.of(player);
            helper.assertTrue(Math.abs(flight.acceleration() - 0.03) < 1e-6 && Math.abs(flight.maxSpeed() - 0.5) < 1e-6,
                    "starter handling changed: " + flight);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void modulesInstallAndRemoveByMount(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 62_000.5, 80, 0.5);
        try {
            int slot = put(player, 3, new ItemStack(ModItems.STORAGE_MK1.get()));
            helper.assertTrue(Bodies.installModule(player, HULL_STORAGE, slot) == BodyRules.Check.OK, "install failed");
            helper.assertTrue(player.getInventory().items.get(slot).isEmpty(), "module not taken from the inventory");
            helper.assertTrue(Bodies.stats(player).inventorySlots() == 27, "storage didn't add a row");
            helper.assertTrue(DustData.capacity(player) > 200f, "storage didn't add dust capacity");

            put(player, 4, new ItemStack(ModItems.THRUSTER_MK1.get()));
            helper.assertTrue(Bodies.installModule(player, HULL_STORAGE, 4) == BodyRules.Check.WRONG_MOUNT, "thruster on a storage mount");
            helper.assertTrue(Bodies.installModule(player, new BodyData.Mount("hull", ModuleKind.THRUSTER, 0), 4)
                    == BodyRules.Check.NO_SUCH_MOUNT, "the hull has no thruster mount");
            put(player, 5, new ItemStack(ModItems.THRUSTER_MK2.get()));
            helper.assertTrue(Bodies.installModule(player, new BodyData.Mount("rotor_front_right", ModuleKind.THRUSTER, 0), 5)
                    == BodyRules.Check.TIER_TOO_HIGH, "Mk II on a Mk I core");

            helper.assertTrue(Bodies.removeModule(player, HULL_STORAGE) == BodyRules.Check.OK, "remove failed");
            helper.assertTrue(player.getInventory().contains(stack -> stack.is(ModItems.STORAGE_MK1.get())), "removed module not returned");
            helper.assertTrue(Bodies.removeModule(player, HULL_CORE) == BodyRules.Check.REQUIRED, "core module removed");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void sectionsComeOffWithTheirModules(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 62_500.5, 80, 0.5);
        try {
            helper.assertTrue(Bodies.removeSection(player, "rotor_front_left") == BodyRules.Check.OK, "remove failed");
            helper.assertTrue(player.getInventory().contains(stack -> stack.is(ModItems.ROTOR_ARM.get())), "section not returned");
            helper.assertTrue(player.getInventory().contains(stack -> stack.is(ModItems.THRUSTER_MK1.get())), "its thruster not returned");
            helper.assertTrue(Handling.of(player).acceleration() == 0.0, "still thrusting without the arm");
            helper.assertTrue(Bodies.view(player).missing().size() == 1, "missing count");
            helper.assertTrue(Bodies.removeSection(player, "hull") == BodyRules.Check.REQUIRED, "core section removed");

            int claw = put(player, 8, new ItemStack(ModItems.TOOL_CLAW.get()));
            helper.assertTrue(Bodies.installSection(player, "rotor_front_left", claw) == BodyRules.Check.WRONG_SOCKET, "claw on a rotor socket");
            int arm = TestPlayers.slotOf(player.getInventory(), ModItems.ROTOR_ARM.get());
            helper.assertTrue(Bodies.installSection(player, "rotor_front_left", arm) == BodyRules.Check.OK, "arm not reinstalled");
            helper.assertTrue(Bodies.view(player).missing().isEmpty(), "socket still empty");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A body stays the frame it was built on (shell-only-frames, the owner's yes of 2026-12-22): another frame's core section is refused both
     * ways, up and down, whatever core the body has, and the refusal changes nothing: the body, the item in its slot and the shell list are as
     * they were. The refusal of the frame comes before that of the tier, which would send the player after a stronger core for nothing.
     */
    @GameTest(template = "empty")
    public static void anotherFramesCoreSectionIsRefusedBothWays(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 63_000.5, 80, 0.5);
        try {
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.SCALE) - 0.4) < 1e-6, "not a Drone's size to begin with");
            refused(helper, player, "hull", new ItemStack(ModItems.MECH_TORSO.get()), "a Mech torso on a Drone's Mk I core");
            put(player, 1, new ItemStack(ModItems.CORE_MK2.get()));
            helper.assertTrue(Bodies.installModule(player, HULL_CORE, 1) == BodyRules.Check.OK, "core swap failed");
            helper.assertTrue(player.getInventory().items.get(1).is(ModItems.CORE_MK1.get()), "old core not returned to the slot");
            helper.assertTrue(player.getData(ModAttachments.ENERGY).capacity() == 250f, "Mk II capacity not applied");
            refused(helper, player, "hull", new ItemStack(ModItems.MECH_TORSO.get()), "a Mech torso on a Drone's Mk II core");
            refused(helper, player, "hull", new ItemStack(ModItems.COLOSSUS_TORSO.get()), "a Colossus torso on a Drone");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.SCALE) - 0.4) < 1e-6, "a refused torso changed the size");

            BodyData mech = Bodies.preset(BuiltinBodies.MECH);
            Bodies.store(player, mech.withModule(new BodyData.Mount("torso", ModuleKind.CORE, 0), new ItemStack(ModItems.CORE_MK4.get())));
            refused(helper, player, "torso", new ItemStack(ModItems.DRONE_HULL.get()), "a Drone hull on a Mech");
            refused(helper, player, "torso", new ItemStack(ModItems.COLOSSUS_TORSO.get()), "a Colossus torso on a Mech with a strong core");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Offers {@code stack} from slot 0 to {@code socket}, and fails unless it is refused as another frame's with nothing changed. */
    private static void refused(GameTestHelper helper, ServerPlayer player, String socket, ItemStack stack, String what) {
        put(player, 0, stack.copy());
        BodyData before = Bodies.data(player);
        List<com.voidreclaimer.link.LinkState.KnownShell> shells = com.voidreclaimer.link.Links.state(player).shells();
        BodyRules.Check check = Bodies.installSection(player, socket, 0);
        helper.assertTrue(check == BodyRules.Check.OTHER_FRAME, what + ": " + check);
        helper.assertTrue(Bodies.data(player).equals(before), what + " was refused, but the body changed");
        helper.assertTrue(ItemStack.matches(player.getInventory().items.get(0), stack), what + " was refused, but its slot holds " + player.getInventory().items.get(0));
        helper.assertTrue(com.voidreclaimer.link.Links.state(player).shells().equals(shells), what + " was refused, but the shell list changed");
    }

    /**
     * A core section of the body's own frame takes the place of a worn one, on a Drone and on a Mech: the old one comes back, and every other
     * section and every module stays where it was.
     */
    @GameTest(template = "empty")
    public static void aCoreSectionOfTheSameFrameReplacesAWornOne(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 63_000.5, 80, 0.5);
        try {
            for (var spare : java.util.Map.of(BuiltinBodies.DRONE, ModItems.DRONE_HULL.get(), BuiltinBodies.MECH, ModItems.MECH_TORSO.get()).entrySet()) {
                String frame = spare.getKey().location().getPath();
                BodyData body = Bodies.preset(spare.getKey());
                String socket = body.coreSocket();
                ItemStack worn = body.core();
                worn = com.voidreclaimer.body.Wear.withCondition(worn, 0.5f);
                body = body.withSection(socket, worn);
                Bodies.store(player, body);
                player.getInventory().clearContent();
                put(player, 0, new ItemStack(spare.getValue()));
                BodyRules.Check check = Bodies.installSection(player, socket, 0);
                helper.assertTrue(check == BodyRules.Check.OK, "a " + frame + " refused its own core section: " + check);
                BodyData after = Bodies.data(player);
                helper.assertTrue(ItemStack.matches(after.core(), new ItemStack(spare.getValue())), "the " + frame + " wears " + after.core());
                helper.assertTrue(ItemStack.matches(player.getInventory().items.get(0), worn), "the worn one of the " + frame + " is not back: " + player.getInventory().items.get(0));
                helper.assertTrue(after.equals(body.withSection(socket, new ItemStack(spare.getValue()))), "more than its core section changed on the " + frame);
            }

            // The back socket takes a Drone rotor arm as a jetpack.
            helper.assertTrue(Bodies.chassisKey(Bodies.data(player)).isPresent(), "no chassis");
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(Bodies.removeSection(player, "back") == BodyRules.Check.OK, "the jetpack not taken off");
            player.getInventory().clearContent();
            put(player, 2, new ItemStack(ModItems.ROTOR_ARM.get()));
            helper.assertTrue(Bodies.installSection(player, "back", 2) == BodyRules.Check.OK, "jetpack refused");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A swap that sends a module back says so in chat by its name: a plain forearm for a Mk II one, which has a tool mount of its own. */
    @GameTest(template = "empty")
    public static void aSwapThatSendsAModuleBackNamesIt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 63_000.5, 80, 0.5);
        try {
            BodyData.Mount tool = new BodyData.Mount("left_forearm", ModuleKind.TOOL, 0);
            ItemStack beam = new ItemStack(ModItems.TRACTOR_BEAM.get());
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH).withModule(tool, ItemStack.EMPTY)
                    .withSection("left_forearm", new ItemStack(ModItems.MECH_FOREARM_MK2.get())).withModule(tool, beam));
            player.getInventory().clearContent();
            put(player, 0, new ItemStack(ModItems.MECH_FOREARM.get()));
            var chat = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            helper.assertTrue(Bodies.installSection(player, "left_forearm", 0) == BodyRules.Check.OK, "the plain forearm was refused");
            helper.assertTrue(player.getInventory().contains(beam), "the tool did not come back");
            // Read before it is given back: a stack the inventory has taken in is empty, and an empty stack reads as Air.
            String told = chat.stream().map(packet -> ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet).content().getString())
                    .collect(java.util.stream.Collectors.joining(" | "));
            helper.assertTrue(told.contains(beam.getHoverName().getString()) && told.contains("returned") && !told.contains("Air"),
                    "the chat should name the tool and not Air; it said: " + told);
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    /**
     * A Mech (scale 1.0, a box 0.6 by 1.8; the owner, 2026-12-22) goes along a passage one block wide and two high, where the Mech of before
     * (0.72 by 2.16) was stopped at its mouth. A Colossus, on the same model, is as big as before: 3 by 9.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMechGoesThroughATwoBlockPassage(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_674_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            net.minecraft.server.level.ServerLevel space = player.serverLevel();
            Iterable<BlockPos> rock = BlockPos.betweenClosed(pos.offset(-1, -1, 2), pos.offset(1, 2, 4));
            try {
                rock.forEach(p -> space.setBlock(p, p.getX() == pos.getX() && (p.getY() == pos.getY() || p.getY() == pos.getY() + 1)
                        ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState(), 3));
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
                player.refreshDimensions();
                helper.assertTrue(Math.abs(player.getBbWidth() - 0.6) < 1e-4 && Math.abs(player.getBbHeight() - 1.8) < 1e-4,
                        "a Mech's box is " + player.getBbWidth() + " by " + player.getBbHeight() + ", not 0.6 by 1.8");
                player.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0.0, 0.0, 6.0));
                helper.assertTrue(Math.abs(player.getZ() - (pos.getZ() + 6.5)) < 1e-6, "the Mech got " + (player.getZ() - pos.getZ() - 0.5)
                        + " of 6 blocks along the passage");
                Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
                player.refreshDimensions();
                helper.assertTrue(Math.abs(player.getBbWidth() - 3.0) < 1e-4 && Math.abs(player.getBbHeight() - 9.0) < 1e-4,
                        "a Colossus's box is " + player.getBbWidth() + " by " + player.getBbHeight() + ", not 3 by 9");
            } finally {
                rock.forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A saved body whose chassis has left the game loads and flies as a Drone, whether its pieces are gone too or not. Pieces the game still
     * knows are handed back, for the Drone has no such sockets; pieces it no longer knows are kept as saved, with their sockets, and written
     * back. Here it is the Ship's (the Frigate, gone since 2026-12-22): its core named {@code void_reclaimer:ship}.
     */
    @GameTest(template = "empty")
    public static void aBodyWhoseChassisIsGoneStillLoads(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 63_500.5, 80, 0.5);
        try {
            RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
            for (boolean known : new boolean[] {true, false}) {
                String what = known ? "the pieces known" : "the pieces gone too";
                CompoundTag saved = goneShip(known);
                BodyData body = BodyData.CODEC.parse(ops, saved).getOrThrow();
                helper.assertTrue(body.sections().size() == (known ? 2 : 0) && body.unread().sections().size() == (known ? 0 : 2),
                        what + ": read " + body.sections() + ", kept " + body.unread());
                player.getInventory().clearContent();
                player.setData(ModAttachments.BODY, body);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                        new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player));
                player.doTick();
                helper.assertTrue(Bodies.chassis(player.registryAccess(), Bodies.data(player)).coreSocket().equals("hull"), what + ": it is no Drone");
                helper.assertTrue(Float.isFinite(player.getMaxHealth()) && player.getMaxHealth() > 0f && player.isAlive(), what + ": health " + player.getMaxHealth());
                int keels = player.getInventory().countItem(Items.IRON_BLOCK);
                int cores = player.getInventory().countItem(ModItems.CORE_MK3.get());
                BodyData after = Bodies.data(player);
                helper.assertTrue(keels == (known ? 2 : 0) && after.pending().isEmpty(), what + ": handed back " + keels + " of 2 pieces");
                helper.assertTrue(cores == 1, what + ": its core is lost");
                CompoundTag again = (CompoundTag) BodyData.CODEC.encodeStart(ops, after).getOrThrow();
                helper.assertTrue(known || again.getList("sections", Tag.TAG_COMPOUND).equals(saved.getList("sections", Tag.TAG_COMPOUND)),
                        what + ": not written back as saved: " + again);
            }
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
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
        body.put("modules", list(core));
        return body;
    }

    /**
     * A part from a mod that has gone is kept as saved, in a socket, on a mount or waiting to be handed back, and written back unchanged,
     * so it comes back when its mod does: into its place, or handed back if another part took the place meanwhile.
     */
    @GameTest(template = "empty")
    public static void aGoneModsPartsAreKeptAsSaved(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, access);
        BodyData starter = Bodies.starter();
        CompoundTag saved = (CompoundTag) BodyData.CODEC.encodeStart(ops, starter).getOrThrow();
        ListTag sections = saved.getList("sections", Tag.TAG_COMPOUND);
        ListTag modules = saved.getList("modules", Tag.TAG_COMPOUND);
        helper.assertTrue(!sections.isEmpty() && !modules.isEmpty() && !saved.contains("pending"), "the starter saved oddly: " + saved);
        // A gone section on a socket a part fills now, a gone thruster on a free mount, and a gone item waiting to be handed back.
        CompoundTag goneSection = sections.getCompound(0).copy();
        String takenSocket = goneSection.getString("socket");
        goneSection.put("item", item("gone_mod:part"));
        sections.add(goneSection);
        CompoundTag goneModule = modules.getCompound(0).copy();
        BodyData.Mount freeMount = new BodyData.Mount("rotor_front_right", ModuleKind.THRUSTER, 0);
        goneModule.put("mount", BodyData.Mount.CODEC.encodeStart(ops, freeMount).getOrThrow());
        goneModule.put("item", item("gone_mod:part"));
        modules.add(goneModule);
        saved.put("pending", list(item("gone_mod:part")));

        BodyData body = BodyData.CODEC.parse(ops, saved).getOrThrow();
        helper.assertTrue(body.sections().size() == starter.sections().size() && ItemStack.matches(body.section(takenSocket), starter.section(takenSocket)),
                "the readable sections changed: " + body.sections());
        helper.assertTrue(body.modules().size() == starter.modules().size() && body.module(freeMount).isEmpty(),
                "the readable modules changed: " + body.modules());
        helper.assertTrue(body.pending().isEmpty(), "something unreadable was handed back: " + body.pending());
        BodyData.Unread unread = body.unread();
        helper.assertTrue(unread.sections().size() == 1 && unread.modules().size() == 1 && unread.pending().size() == 1,
                "not kept as saved: " + unread);

        Tag again = BodyData.CODEC.encodeStart(ops, body).getOrThrow();
        helper.assertTrue(again.equals(saved), "not written back as saved:\n" + again + "\n" + saved);
        helper.assertTrue(body.withActiveTool(0).unread().equals(unread), "a change of tool lost the kept entries");
        // Handing out what waits does this every tick a player has something waiting.
        helper.assertTrue(body.withPending(List.of()).unread().equals(unread), "handing out what was waiting lost the kept entries");
        var view = Bodies.preview(body, access);
        String core = view.chassis().coreSocket();
        helper.assertTrue(BodyRules.installSection(view, core, body.section(core).copy()).body().unread().equals(unread),
                "fitting a core again lost the kept entries");
        var snapshot = new com.voidreclaimer.link.BodySnapshot(body, com.voidreclaimer.energy.EnergyData.createDefault(),
                com.voidreclaimer.tether.TetherData.NONE, new ListTag(), 0, 20f, new ListTag());
        helper.assertTrue(com.voidreclaimer.link.BodySnapshot.load(snapshot.save(access), access).orElseThrow().body().unread().equals(unread),
                "a body moved by a link lost the kept entries");
        helper.assertTrue(BodyRules.normalize(body, Bodies.preview(body, access).chassis()).body().unread().equals(unread),
                "normalizing lost the kept entries");

        // The mod is back (stone stands in for its part).
        CompoundTag back = (CompoundTag) again.copy();
        for (String key : List.of("sections", "modules", "pending")) {
            ListTag entries = back.getList(key, Tag.TAG_COMPOUND);
            CompoundTag last = entries.getCompound(entries.size() - 1);
            (key.equals("pending") ? last : last.getCompound("item")).putString("id", "minecraft:stone");
        }
        BodyData returned = BodyData.CODEC.parse(ops, back).getOrThrow();
        helper.assertTrue(returned.unread().equals(BodyData.Unread.NONE), "still kept as saved: " + returned.unread());
        helper.assertTrue(ItemStack.matches(returned.section(takenSocket), starter.section(takenSocket)), "the part in the socket was pushed out");
        helper.assertTrue(returned.module(freeMount).is(Items.STONE), "the thruster didn't come back to its mount");
        helper.assertTrue(returned.pending().size() == 2 && returned.pending().stream().allMatch(stack -> stack.is(Items.STONE)),
                "the section whose socket was taken, and the item waiting, aren't both handed back: " + returned.pending());
        helper.succeed();
    }

    /**
     * A Mech docked in a leviathan, with a Drone docked in the Mech (modular body PR 1b), goes wherever the leviathan's body goes: saved with real
     * parts and read back, a section fitted or taken off, normalized and moved by a link.
     */
    @GameTest(template = "empty")
    public static void aDockedBodyGoesWhereverItsFrameGoes(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, access);
        BodyData mech = Bodies.preset(BuiltinBodies.MECH).withDocked(Bodies.preset(BuiltinBodies.DRONE));
        BodyData leviathan = TestBodies.of(helper, TestBodies.LEVIATHAN).withDocked(mech);
        BodyData read = BodyData.CODEC.parse(ops, BodyData.CODEC.encodeStart(ops, leviathan).getOrThrow()).getOrThrow();
        helper.assertTrue(read.equals(leviathan) && mech.equals(read.docked()), "the leviathan read back holds " + read.docked());

        var view = Bodies.preview(leviathan, access);
        String core = view.chassis().coreSocket();
        String other = leviathan.sections().keySet().stream().filter(socket -> !socket.equals(core)).findFirst().orElseThrow();
        helper.assertTrue(mech.equals(BodyRules.installSection(view, core, leviathan.section(core).copy()).body().docked()),
                "fitting a core again lost the docked Mech");
        helper.assertTrue(mech.equals(BodyRules.removeSection(view, other).body().docked()), "taking off the " + other + " lost the docked Mech");
        helper.assertTrue(mech.equals(BodyRules.normalize(leviathan, view.chassis()).body().docked()), "normalizing lost the docked Mech");

        var snapshot = new com.voidreclaimer.link.BodySnapshot(leviathan, com.voidreclaimer.energy.EnergyData.createDefault(),
                com.voidreclaimer.tether.TetherData.NONE, new ListTag(), 0, 20f, new ListTag());
        helper.assertTrue(mech.equals(com.voidreclaimer.link.BodySnapshot.load(snapshot.save(access), access).orElseThrow().body().docked()),
                "a body moved by a link lost the docked Mech");
        helper.succeed();
    }

    /**
     * A body with two cores, as a datapack's section with two core mounts makes one: their stores add up, and the weakest sets the tier. An
     * empty core mount stays empty as the body loads.
     */
    @GameTest(template = "empty")
    public static void twoCoresAddUpAndTheWeakestSetsTheTier(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, access);
        BodyData.Mount first = new BodyData.Mount("hull", ModuleKind.CORE, 0);
        BodyData.Mount second = new BodyData.Mount("hull", ModuleKind.CORE, 1);
        ItemStack mk3 = new ItemStack(ModItems.CORE_MK3.get());
        BodyData whole = TestBodies.withSecondCore(Bodies.preset(BuiltinBodies.DRONE).withModule(first, mk3), mk3);
        BodyData alone = whole.withModule(second, ItemStack.EMPTY);
        helper.assertTrue(BodyData.CODEC.parse(ops, BodyData.CODEC.encodeStart(ops, alone).getOrThrow()).getOrThrow().module(second).isEmpty(),
                "an empty core mount was filled as the body loaded");
        float one = Bodies.preview(alone, access).stats().energyCapacity();
        float two = Bodies.preview(whole, access).stats().energyCapacity();
        helper.assertTrue(one > 0f && Math.abs(two - 2f * one) < 0.01f, "two Mk III cores hold " + two + ", one holds " + one);
        BodyData mixed = whole.withModule(second, new ItemStack(ModItems.CORE_MK1.get()));
        helper.assertTrue(Bodies.preview(whole, access).stats().coreTier() == 3 && Bodies.preview(mixed, access).stats().coreTier() == 1,
                "the weakest core does not set the tier: " + Bodies.preview(whole, access).stats().coreTier() + " and " + Bodies.preview(mixed, access).stats().coreTier());
        helper.succeed();
    }

    /** A heavy body gains less in a tick than vanilla's smallest speed, which would zero it every tick: a body that heavy never starts. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHeavyBodyCanStartFromRest(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(180_000, 300, 0);
        com.voidreclaimer.gametest.TestAreas.inLoadedArea(helper, origin, 1, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setDeltaMovement(0.002, 0.002, 0.002);
            player.aiStep();
            helper.assertTrue(player.getDeltaMovement().length() > 0.003, "a slow start was zeroed: " + player.getDeltaMovement());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static CompoundTag item(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putInt("count", 1);
        return tag;
    }

    private static ListTag list(CompoundTag... items) {
        ListTag list = new ListTag();
        for (CompoundTag item : items) {
            list.add(item);
        }
        return list;
    }

    @GameTest(template = "empty")
    public static void lockedSlotsTakeNothingNewButCanBeEmptied(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 64_000.5, 80, 0.5);
        try {
            Inventory inventory = player.getInventory();
            inventory.items.set(30, new ItemStack(Items.DIRT, 5)); // a legacy item in a now-locked row
            for (int i = 0; i < 18; i++) {
                inventory.items.set(i, new ItemStack(Items.STONE, 64));
            }
            helper.assertTrue(InventoryLock.isLocked(player, 18) && !InventoryLock.isLocked(player, 17), "lock boundary");
            helper.assertFalse(inventory.add(new ItemStack(Items.COBBLESTONE)), "added into a locked slot");
            helper.assertFalse(inventory.add(new ItemStack(Items.DIRT)), "merged into a locked slot");
            for (int i = 18; i < 36; i++) {
                if (i != 30) {
                    helper.assertTrue(inventory.items.get(i).isEmpty(), "locked slot " + i + " filled");
                }
            }
            Slot locked = player.inventoryMenu.slots.stream()
                    .filter(s -> s.container == inventory && s.getContainerSlot() == 30).findFirst().orElseThrow();
            helper.assertFalse(locked.mayPlace(new ItemStack(Items.STONE)), "menu slot accepts items");
            helper.assertTrue(locked.mayPickup(player), "legacy item trapped");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void naniteModuleBuildsWithAnEmptyHand(GameTestHelper helper) {
        BlockPos origin = new BlockPos(65_000, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 8, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.NANITE_SWARM.get()));
                put(player, 5, new ItemStack(ModItems.SCAFFOLD.get(), 4));
                BlockPos target = Nanites.target(player, Modules.naniteRange(player));

                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                Modules.use(player);
                helper.assertTrue(player.serverLevel().getBlockState(target).isAir(), "built with a busy hand");

                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                Modules.use(player);
                helper.assertTrue(player.serverLevel().getBlockState(target).is(ModBlocks.SCAFFOLD.get()), "module didn't build");
                helper.assertTrue(player.getCooldowns().isOnCooldown(ModItems.NANITE_SWARM.get()), "no cooldown");

                Modules.setNaniteRange(player, 6);
                helper.assertTrue(Modules.naniteRange(player) == 6, "range not stored on the module");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty")
    public static void gatheringOneKindReachesExpansion(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 66_000.5, 80, 0.5);
        try {
            // Gathered, not held: a full store of dust given back (a refund) does not count, and 200 spread over kinds does not either.
            player.setData(ModAttachments.DUST, DustData.of(DustData.capacity(player), 0, 0, 0));
            player.setData(ModAttachments.DUST_COLLECTED, DustData.of(Milestones.EXPANSION_DUST - 1f, Milestones.EXPANSION_DUST - 1f, 0, 0));
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.EXPANSION), "unlocked below 200 of one kind");
            player.setData(ModAttachments.DUST_COLLECTED, DustData.of(Milestones.EXPANSION_DUST, 0, 0, 0));
            Replicator.checkMilestones(player);
            // The owner's answer of 2026-12-22: the first base comes first, and the dust gathered before it counts once it stands.
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.EXPANSION), "unlocked with no first base");
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.FIRST_STRUCTURE));
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.EXPANSION), "not unlocked at 200 of one kind");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Taking off a storage module locks its own rows again, so room is counted without them. */
    @GameTest(template = "empty")
    public static void removingStorageIsRefusedWhenItsRowsWereTheOnlyRoom(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 81_000.5, 80, 0.5);
        try {
            Inventory inventory = player.getInventory();
            put(player, 0, new ItemStack(ModItems.STORAGE_MK1.get()));
            helper.assertTrue(Bodies.installModule(player, HULL_STORAGE, 0) == BodyRules.Check.OK, "storage not installed");
            helper.assertTrue(Bodies.stats(player).inventorySlots() > 18, "storage added no rows");
            for (int i = 0; i < 18; i++) {
                put(player, i, new ItemStack(Items.STONE, 64));
            }
            helper.assertTrue(Bodies.removeModule(player, HULL_STORAGE) != BodyRules.Check.OK, "removal accepted with no room left");
            helper.assertTrue(Bodies.data(player).module(HULL_STORAGE).is(ModItems.STORAGE_MK1.get()), "module lost on a refused removal");
            helper.assertTrue(player.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(8)).isEmpty(),
                    "the module was dropped into space");

            put(player, 0, ItemStack.EMPTY);
            helper.assertTrue(Bodies.removeModule(player, HULL_STORAGE) == BodyRules.Check.OK, "removal refused with a free slot");
            helper.assertTrue(inventory.contains(stack -> stack.is(ModItems.STORAGE_MK1.get())), "module not returned");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A transient max health modifier is not saved, and vanilla clamps the saved health to the max it finds at load. */
    @GameTest(template = "empty")
    public static void bodyHealthModifierIsSavedWithThePlayer(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 82_000.5, 80, 0.5);
        try {
            Bodies.apply(player);
            CompoundTag saved = player.saveWithoutId(new CompoundTag());
            boolean found = false;
            for (Tag tag : saved.getList("attributes", Tag.TAG_COMPOUND)) {
                CompoundTag attribute = (CompoundTag) tag;
                if (attribute.getString("id").equals("minecraft:generic.max_health")) {
                    found = !attribute.getList("modifiers", Tag.TAG_COMPOUND).isEmpty();
                }
            }
            helper.assertTrue(found, "the body's max health is not in the saved attributes: " + saved.get("attributes"));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Thruster flight hides the sneak key from the server, so the client reports it with the tool use. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void naniteBuildsAgainstABlockOnTheReportedSneak(GameTestHelper helper) {
        BlockPos origin = new BlockPos(83_000, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 8, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.NANITE_SWARM.get()));
                put(player, 5, new ItemStack(ModItems.SCAFFOLD.get(), 4));
                player.setYRot(0f);
                player.setXRot(0f);
                BlockPos wall = BlockPos.containing(player.getEyePosition().add(0, 0, 2));
                player.serverLevel().setBlock(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                BlockPos built = wall.north();

                helper.assertFalse(player.isShiftKeyDown(), "the test player is sneaking");
                Modules.use(player, false);
                helper.assertTrue(player.serverLevel().getBlockState(built).isAir(), "built against a block without sneak");
                Modules.use(player, true);
                helper.assertTrue(player.serverLevel().getBlockState(built).is(ModBlocks.SCAFFOLD.get()), "no build on the reported sneak");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** The assembly view's hover preview has to say what really happens when the part goes in. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aPreviewMatchesWhatInstallingReallyDoes(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 94_500.5, 80, 0.5);
        try {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.STORAGE_MK1.get()));
            var view = Bodies.view(player);
            var mount = view.mounts().stream().filter(m -> m.kind() == com.voidreclaimer.api.body.ModuleKind.STORAGE && view.data().module(m).isEmpty()).findFirst().orElse(null);
            helper.assertTrue(mount != null, "the starter body has no free storage mount");
            var stack = player.getMainHandItem();
            var preview = Bodies.withModule(view, mount, stack, player.registryAccess());
            helper.assertTrue(view.data().module(mount).isEmpty(), "the preview changed the real body");
            helper.assertTrue(Bodies.installModule(player, mount, player.getInventory().selected) == com.voidreclaimer.body.BodyRules.Check.OK, "the install was refused");
            var real = Bodies.stats(player);
            helper.assertTrue(real.equals(preview.stats()), "preview " + preview.stats() + " but really " + real);
            helper.assertFalse(com.voidreclaimer.body.assembly.StatDelta.between(view.stats(), real).isEmpty(), "storage changed nothing, so this checks nothing");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The assembly view marks what a held Blueprint wants changed. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aBlueprintKnowsWhichSocketsDifferFromTheBody(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 94_600.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
            var paper = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.BODY_BLUEPRINT.get());
            com.voidreclaimer.body.Blueprints.save(player, paper);
            var design = paper.get(com.voidreclaimer.registry.ModDataComponents.BLUEPRINT.get());
            helper.assertTrue(design != null, "nothing was saved");
            helper.assertTrue(design.differsFrom(Bodies.data(player)).isEmpty(), "a body differs from its own design: " + design.differsFrom(Bodies.data(player)));
            var view = Bodies.view(player);
            var changed = com.voidreclaimer.body.BodyRules.removeSection(view, "left_hand").body();
            helper.assertTrue(design.differsFrom(changed).equals(java.util.Set.of("left_hand")), "after taking a hand off: " + design.differsFrom(changed));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Save on the Body tab works on any item in {@code #void_reclaimer:body_blueprints}: the test pack adds Paper; a Stick is refused. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void anyItemInTheBlueprintTagHoldsADesign(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 94_700.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
            player.getInventory().clearContent();
            player.getInventory().setItem(3, new ItemStack(Items.PAPER));
            player.getInventory().setItem(4, new ItemStack(Items.STICK));
            var save = com.voidreclaimer.network.BodyActionPayload.Action.BLUEPRINT_SAVE;
            com.voidreclaimer.network.BodyActionPayload.applyBlueprint(player, com.voidreclaimer.network.BodyActionPayload.blueprint(save, 3));
            com.voidreclaimer.network.BodyActionPayload.applyBlueprint(player, com.voidreclaimer.network.BodyActionPayload.blueprint(save, 4));
            var blueprint = com.voidreclaimer.registry.ModDataComponents.BLUEPRINT.get();
            helper.assertTrue(player.getInventory().getItem(3).has(blueprint), "Paper is in the tag but held no design");
            helper.assertFalse(player.getInventory().getItem(4).has(blueprint), "a Stick is not in the tag but took a design");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * The chassis codec's two checks on a basic body (api/body/Chassis): the Mech's own chassis reads back as written; with a section
     * for a socket the chassis does not have, or with nothing in its core socket, it is refused, and the error says which.
     */
    @GameTest(template = "empty")
    public static void aChassisRefusesABasicBodyThatDoesNotFitIt(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        com.voidreclaimer.api.body.Chassis mech = access.registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS).get(BuiltinBodies.MECH);
        helper.assertTrue(mech != null && mech.basicBody().isPresent(), "the Mech's chassis has no basic body to test with");
        RegistryOps<com.google.gson.JsonElement> ops = RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, access);
        com.google.gson.JsonObject written = com.voidreclaimer.api.body.Chassis.CODEC.encodeStart(ops, mech).getOrThrow().getAsJsonObject();
        var back = com.voidreclaimer.api.body.Chassis.CODEC.parse(ops, written);
        helper.assertTrue(back.isSuccess(), "the Mech's own chassis did not read back: " + back.error().map(e -> e.message()).orElse(""));
        helper.assertTrue(back.getOrThrow().basicBody().get().sections().keySet().equals(mech.basicBody().get().sections().keySet()),
                "the basic body's sections changed on the way: " + back.getOrThrow().basicBody().get().sections().keySet());
        String core = written.get("core_socket").getAsString();

        com.google.gson.JsonObject extra = written.deepCopy();
        com.google.gson.JsonObject extraSections = extra.getAsJsonObject("basic_body").getAsJsonObject("sections");
        extraSections.add("no_such_socket", extraSections.get(core).deepCopy());
        var refusedExtra = com.voidreclaimer.api.body.Chassis.CODEC.parse(ops, extra);
        String extraError = refusedExtra.error().map(e -> e.message()).orElse("no error");
        helper.assertTrue(refusedExtra.isError() && extraError.contains("basic body has a section for unknown socket no_such_socket"),
                "a section for an unknown socket gave: " + extraError);

        com.google.gson.JsonObject hollow = written.deepCopy();
        hollow.getAsJsonObject("basic_body").getAsJsonObject("sections").remove(core);
        var refusedHollow = com.voidreclaimer.api.body.Chassis.CODEC.parse(ops, hollow);
        String hollowError = refusedHollow.error().map(e -> e.message()).orElse("no error");
        helper.assertTrue(refusedHollow.isError() && hollowError.contains("basic body has no section in the core socket " + core),
                "a basic body with nothing in the core socket gave: " + hollowError);
        helper.succeed();
    }
}
