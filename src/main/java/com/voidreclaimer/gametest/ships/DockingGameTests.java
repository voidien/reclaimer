package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.held.HeldPlayerGameTests;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Docks;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.network.SeparateBodyPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A body docked in a frame as its core, with the game's own parts (the Modular Body page, rows {@code n1119k-body-core} and
 * {@code n1119k-body-adds}; modular body PR 2a): its core runs the frame, so the tier and the energy store are its core's and not the
 * frame's; its sensors work; and all of it weighs. Then the dock and the undock on the server (modular body PR 2b, {@link Docks}): what moves,
 * what each refusal is, and both across a crash.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DockingGameTests {
    private DockingGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aDockedDronesCoreRunsTheMech(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        BodyData drone = Bodies.preset(BuiltinBodies.DRONE, true);
        BodyData.Mount core = drone.modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.CORE).findFirst().orElseThrow();
        drone = drone.withModule(core, new ItemStack(ModItems.CORE_MK3.get()));
        BodyData mech = Bodies.preset(BuiltinBodies.MECH);
        BodyStats droneStats = Bodies.preview(drone, access).stats();
        BodyStats mechStats = Bodies.preview(mech, access).stats();
        BodyStats docked = Bodies.preview(mech.withDocked(drone), access).stats();

        helper.assertTrue(mechStats.coreTier() == 2 && droneStats.coreTier() == 3, "the presets' cores are not Mk II and Mk III");
        helper.assertTrue(docked.coreTier() == 3, "the docked Drone's Mk III core does not set the tier: " + docked.coreTier());
        int own = com.voidreclaimer.body.Docking.ownCoreTier(mech.withDocked(drone));
        helper.assertTrue(own == 2 && com.voidreclaimer.body.Docking.ownCoreTier(drone) == 3,
                "the frame's look goes by its own Mk II core, not the docked Drone's Mk III: " + own);
        helper.assertTrue(com.voidreclaimer.body.Docking.ownCoreTier(mech.withModule(mech.modules().keySet().stream()
                .filter(mount -> mount.kind() == ModuleKind.CORE).findFirst().orElseThrow(), ItemStack.EMPTY)) == 0, "a body with no core has a core tier");
        helper.assertTrue(docked.energyCapacity() == droneStats.energyCapacity(),
                "the energy store is not the Drone's core's alone: " + docked.energyCapacity() + " for " + droneStats.energyCapacity());
        helper.assertTrue(Math.abs(docked.mass() - (mechStats.mass() + droneStats.mass())) < 1.0E-4,
                "the docked Drone does not weigh what it does: " + docked.mass() + " for " + mechStats.mass() + " + " + droneStats.mass());
        helper.assertTrue(docked.maxHealth() == mechStats.maxHealth(), "the Drone's sections add health: " + docked.maxHealth());
        helper.assertTrue(docked.size().equals(mechStats.size()), "the frame is not a Mech's size");
        helper.assertTrue(!mech.hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.DUST_SENSOR_MODULES))
                        && mech.withDocked(drone).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.DUST_SENSOR_MODULES)),
                "the Drone's Dust Sensor does not work docked");
        helper.succeed();
    }

    /** A full Drone with a Mk III core: its core runs a Mech's parts. */
    private static BodyData droneMk3() {
        BodyData drone = Bodies.preset(BuiltinBodies.DRONE, true);
        BodyData.Mount core = drone.modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.CORE).findFirst().orElseThrow();
        return drone.withModule(core, new ItemStack(ModItems.CORE_MK3.get()));
    }

    /** {@code stack} as an inventory saves it in {@code slot}. */
    private static CompoundTag slotted(ServerPlayer player, ItemStack stack, int slot) {
        CompoundTag tag = (CompoundTag) stack.save(player.registryAccess());
        tag.putByte("Slot", (byte) slot);
        return tag;
    }

    private static List<String> effectIds(List<CompoundTag> effects) {
        return effects.stream().map(effect -> effect.getString("id")).toList();
    }

    /** How many of {@code item} {@code host} holds. */
    private static int holds(BodyHost host, Item item) {
        int count = 0;
        for (int i = 0; i < host.items().size(); i++) {
            ItemStack stack = ItemStack.parseOptional(host.registryAccess(), host.items().getCompound(i));
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    /** How many of {@code item} wait among {@code body}'s pending items. */
    private static int waiting(BodyData body, Item item) {
        return body.pending().stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** A parked frame of {@code player}'s, as a frame that has stood a tick is: not moving. */
    private static BodyHost frame(ServerPlayer player, Vec3 at, BodyData body) {
        BodyHost frame = BodyHost.spawn(player.serverLevel(), at, HostRole.SHELL, body, player.getUUID());
        frame.setOldPosAndRot();
        return frame;
    }

    private static int row(ServerPlayer player, UUID frame) {
        return Links.state(player).shells().stream().map(LinkState.KnownShell::shell).toList().indexOf(frame);
    }

    private static boolean close(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    private static final BlockPos ROUND_TRIP = new BlockPos(398_000, 300, 0);

    /**
     * A Drone docks into its parked Mech and leaves it again. Docked: the Mech's items wait on the body, the two fly on the Mech's health and
     * the Drone's charge. Undocked: the Mech is back under its id, row and a newer link number, with the row the Drone does not open, its own
     * charge and the health the two had; the Drone has its own health back. Nothing is lost or made.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDroneDocksIntoItsMechAndLeavesWithNothingLost(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, ROUND_TRIP, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, ROUND_TRIP.getX() + 0.5, ROUND_TRIP.getY(), ROUND_TRIP.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            var access = player.registryAccess();
            BodyData drone = droneMk3();
            Bodies.store(player, drone);
            player.setHealth(player.getMaxHealth() * 0.5f);
            float droneHealth = player.getHealth();
            EnergyData charge = player.getData(ModAttachments.ENERGY);
            Energy.update(player, new EnergyData(charge.capacity() * 0.5f, charge.capacity(), false), true);
            float power = player.getData(ModAttachments.ENERGY).energy();
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            int open = Bodies.preview(drone, access).stats().inventorySlots();
            helper.assertTrue(open < 36, "the Drone opens every row, so nothing can stay in the frame: " + open);

            BodyHost mech = frame(player, player.position().add(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            UUID id = mech.getUUID();
            int row = row(player, id);
            long epoch = mech.epoch();
            mech.setHealth(mech.getMaxHealth() * 0.75f);
            float frameHealth = mech.getHealth();
            EnergyData own = mech.getData(ModAttachments.ENERGY);
            mech.setData(ModAttachments.ENERGY, new EnergyData(own.capacity() * 0.25f, own.capacity(), false));
            float framePower = mech.getData(ModAttachments.ENERGY).energy();
            ListTag cargo = new ListTag();
            cargo.add(slotted(player, new ItemStack(Items.GOLD_INGOT, 3), open));
            mech.setItems(cargo);
            helper.assertTrue(row >= 0 && framePower > 0f, "the Mech is not on the list, or holds no charge");
            // L76: each keeps its own tether and effects through the dock and the undock.
            TetherData frameTether = TetherData.NONE.withClip(GlobalPos.of(level.dimension(), ROUND_TRIP.offset(40, 0, 0))).withTeleportReadyAt(5_000L);
            mech.setData(ModAttachments.TETHER, frameTether);
            ListTag frameEffects = new ListTag();
            frameEffects.add(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2_400, 1).save());
            mech.setEffects(frameEffects);
            TetherData droneTether = TetherData.NONE.withClip(GlobalPos.of(level.dimension(), ROUND_TRIP.offset(-40, 0, 0))).withClipped(false);
            player.setData(ModAttachments.TETHER, droneTether);
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2_400));

            Links.Result result = Docks.dock(player, mech);
            helper.assertTrue(result == Links.Result.DOCKED, "it did not dock: " + result);
            BodyData whole = Bodies.data(player);
            helper.assertTrue(Bodies.chassisKey(whole).filter(BuiltinBodies.MECH::equals).isPresent() && whole.docked() != null
                    && whole.docked().equals(drone), "the player is not the Drone in the Mech");
            helper.assertTrue(mech.isRemoved(), "the Mech stayed in the world");
            LinkState state = Links.state(player);
            helper.assertTrue(state.known(id).filter(LinkState.KnownShell::gone).isPresent() && row(player, id) == row, "the Mech's row does not say gone, in its place");
            helper.assertTrue(state.docks().size() == 1 && state.docks().get(0).frame().equals(id) && close(state.docks().get(0).health(), droneHealth)
                    && close(state.docks().get(0).frameEnergy(), framePower), "the dock does not keep the Drone's health and the Mech's charge: " + state.docks());
            helper.assertTrue(close(player.getHealth(), frameHealth), "the two do not fly on the Mech's health: " + player.getHealth() + " for " + frameHealth);
            helper.assertTrue(state.docks().get(0).frameTether().equals(frameTether) && effectIds(state.docks().get(0).frameEffects()).equals(List.of("minecraft:speed")),
                    "the dock does not keep the Mech's tether and effects: " + state.docks().get(0).frameTether() + ", " + state.docks().get(0).frameEffects());
            // link docks reads the same (the owner's answer n1128p-dock-readout).
            List<String> readout = com.voidreclaimer.debug.DocksReadout.lines("Dev", state.docks(), level.getGameTime(),
                    net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT::containsKey);
            helper.assertTrue(readout.size() == 4 && readout.get(1).startsWith("  frame " + id.toString().substring(0, 8) + " (link number ")
                    && readout.get(2).startsWith("    its tether: anchored at " + ROUND_TRIP.offset(40, 0, 0).getX() + " ") && readout.get(2).contains(", clipped")
                    && readout.get(3).equals("    its effects (1): minecraft:speed level 2, 120 s"), "link docks reads " + readout);
            helper.assertTrue(player.getData(ModAttachments.TETHER).equals(droneTether) && player.hasEffect(MobEffects.NIGHT_VISION)
                    && !player.hasEffect(MobEffects.MOVEMENT_SPEED), "the two do not keep the Drone's own tether and effects: " + player.getData(ModAttachments.TETHER) + ", " + player.getActiveEffects());
            EnergyData docked = player.getData(ModAttachments.ENERGY);
            helper.assertTrue(close(docked.energy(), power) && close(docked.capacity(), charge.capacity()), "the two do not run on the Drone's charge: " + docked);
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 7 && waiting(whole, Items.GOLD_INGOT) == 3, "the items did not join: " + whole.pending());
            helper.assertTrue(player.position().distanceTo(mech.position()) < 0.01, "the two are not where the Mech was");

            // The gold handed out to a row the Drone does not open, as the waiting items would be, and some iron to one it does.
            Bodies.store(player, whole.withPending(List.of()));
            player.getInventory().setItem(open, new ItemStack(Items.GOLD_INGOT, 3));
            player.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 2));
            player.setHealth(frameHealth - 2f);
            float bothHealth = player.getHealth();

            player.setDeltaMovement(new Vec3(1.0, 0.0, 0.0));
            result = Docks.undock(player);
            helper.assertTrue(result == Links.Result.UNDOCKED, "it did not undock: " + result);
            helper.assertTrue(player.getDeltaMovement().lengthSqr() == 0.0, "the Drone left at the speed the two flew: " + player.getDeltaMovement());
            helper.assertTrue(level.getEntity(id) instanceof BodyHost, "the Mech is not back");
            BodyHost back = (BodyHost) level.getEntity(id);
            helper.assertTrue(back.role() == HostRole.SHELL && player.getUUID().equals(back.owner()) && back.epoch() == epoch + 1,
                    "the Mech is back as a " + back.role() + " at link number " + back.epoch() + ", not a shell at " + (epoch + 1));
            state = Links.state(player);
            helper.assertTrue(row(player, id) == row && state.known(id).filter(known -> !known.gone() && known.epoch() == epoch + 1).isPresent(),
                    "the Mech's row is not its own again, in its place: " + state.known(id));
            helper.assertTrue(state.outbox(id).filter(outbox -> outbox.epoch() == epoch + 1).isPresent() && state.docks().isEmpty(), "no outbox holds the Mech, or the dock stayed");
            helper.assertTrue(Bodies.data(back).docked() == null && Bodies.chassisKey(Bodies.data(back)).filter(BuiltinBodies.MECH::equals).isPresent(), "the parked frame is not a bare Mech");
            BodyData after = Bodies.data(player);
            helper.assertTrue(after.equals(drone), "the player is not the Drone again");
            helper.assertTrue(holds(back, Items.GOLD_INGOT) == 3 && player.getInventory().countItem(Items.GOLD_INGOT) == 0, "the row the Drone lacks did not stay in the Mech");
            // Put back 40 blocks from its anchor, past the leash: unclipped, keeping the anchor and the cooldown (the reviewer's finding).
            helper.assertTrue(back.getData(ModAttachments.TETHER).equals(frameTether.withClipped(false)), "the Mech did not take back its tether, unclipped: " + back.getData(ModAttachments.TETHER));
            // Within its leash, in its level, a frame comes back clipped still.
            TetherData near = TetherData.NONE.withClip(GlobalPos.of(level.dimension(), BlockPos.containing(player.position()).offset(5, 0, 0)));
            helper.assertTrue(Docks.leftClipped(near, player).equals(near), "a frame put back 5 blocks from its anchor came back unclipped: " + Docks.leftClipped(near, player));
            helper.assertTrue(back.effects().equals(frameEffects), "the Mech did not take back its effects as they were: " + back.effects());
            helper.assertTrue(player.getData(ModAttachments.TETHER).equals(droneTether) && player.hasEffect(MobEffects.NIGHT_VISION)
                    && !player.hasEffect(MobEffects.MOVEMENT_SPEED), "the Drone did not keep its own tether and effects: " + player.getData(ModAttachments.TETHER) + ", " + player.getActiveEffects());
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 7 && player.getInventory().countItem(Items.IRON_INGOT) == 2, "the Drone lost its own rows");
            helper.assertTrue(close(player.getHealth(), droneHealth) && close(back.getHealth(), bothHealth),
                    "health: the Drone " + player.getHealth() + " for " + droneHealth + ", the Mech " + back.getHealth() + " for " + bothHealth);
            helper.assertTrue(close(back.getData(ModAttachments.ENERGY).energy(), framePower) && close(player.getData(ModAttachments.ENERGY).energy(), power),
                    "charge: the Mech " + back.getData(ModAttachments.ENERGY).energy() + " for " + framePower + ", the Drone " + player.getData(ModAttachments.ENERGY).energy() + " for " + power);
            Vec3 up = new Vec3(0.0, 0.5, 0.0);
            helper.assertTrue(com.voidreclaimer.body.BoxCollision.move(player, up).move().equals(up), "the Drone is stuck in its Mech");
            helper.assertTrue(TestEventListeners.DOCK_EVENTS.getOrDefault(player.getUUID(), List.of())
                    .equals(List.of("dock " + id, "docked " + id, "undock " + id, "undocked " + id)), "the events: " + TestEventListeners.DOCK_EVENTS.get(player.getUUID()));
            back.discard();
            TestPlayers.remove(player); // not left online for later batches (n1201d-docking-tests-leave-players)
            helper.succeed();
        });
    }

    private static final BlockPos UNREAD = new BlockPos(400_200, 300, 0);

    /**
     * What the frame carried comes with the dock: a stack it can read whole among the items that wait, and one it can't (a gone mod's
     * component) kept as saved beside them, never read stripped of that part or lost (extensibility rule 9).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDockKeepsWhatTheFrameCarriedThatItCantRead(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, UNREAD, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, UNREAD.getX() + 0.5, UNREAD.getY(), UNREAD.getZ() + 0.5);
            Bodies.store(player, droneMk3());
            BodyHost mech = frame(player, player.position().add(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            ListTag carried = new ListTag();
            carried.add(slotted(player, new ItemStack(Items.EMERALD, 2), 0));
            CompoundTag gold = slotted(player, new ItemStack(Items.GOLD_INGOT), 1);
            CompoundTag components = new CompoundTag();
            components.putInt("gone_mod:affix", 1);
            gold.put("components", components);
            carried.add(gold);
            mech.setItems(carried);
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.DOCKED, "it did not dock");
            BodyData body = Bodies.data(player);
            helper.assertTrue(waiting(body, Items.EMERALD) == 2 && waiting(body, Items.GOLD_INGOT) == 0, "the items that wait are " + body.pending());
            helper.assertTrue(body.unread().pending().size() == 1 && body.unread().pending().get(0) instanceof CompoundTag kept
                            && kept.getString("id").equals("minecraft:gold_ingot") && kept.getCompound("components").contains("gone_mod:affix") && !kept.contains("Slot"),
                    "what it can't read wasn't kept whole, as saved: " + body.unread().pending());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static final BlockPos REFUSALS = new BlockPos(398_400, 300, 0);

    /**
     * What the player is told of a dock into {@code frame} refused for {@code result}: the message {@code key} with the reason and the two
     * numbers, what was measured over the most allowed; and the measure is over the most, as the rule the message states says.
     */
    private static void assertSaid(GameTestHelper helper, ServerPlayer player, Links.Result result, BodyHost frame, String key, String measured, String most) {
        List<net.minecraft.network.protocol.Packet<?>> sent = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
        Docks.say(player, result, frame);
        TestPlayers.stopRecording(player);
        Docks.Gate gate = Docks.gate(player, frame);
        String said = sent.isEmpty() ? "nothing" : ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) sent.get(0)).content().getContents().toString();
        boolean right = sent.size() == 1 && ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) sent.get(0)).overlay()
                && ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) sent.get(0)).content().getContents()
                instanceof net.minecraft.network.chat.contents.TranslatableContents words && words.getKey().equals(key) && words.getArgs().length == 3
                && measured.equals(words.getArgs()[1]) && most.equals(words.getArgs()[2]);
        helper.assertTrue(right, "the refusal said " + said + ", not " + key + " with " + measured + " of " + most);
        helper.assertTrue(gate.refusal() == result && gate.measured() > gate.most(), "the gate's numbers " + gate + " do not refuse it");
    }

    /** Each rule that can refuse a dock or an undock, one at a time, and the core of a frame with a body docked in it stays as it is. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDockIsRefusedUnlessEveryRuleHolds(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, REFUSALS, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, REFUSALS.getX() + 0.5, REFUSALS.getY(), REFUSALS.getZ() + 0.5);
            var access = player.registryAccess();
            Bodies.store(player, droneMk3());
            Vec3 near = player.position().add(2.0, 0.0, 0.0);
            helper.assertTrue(Docks.undock(player) == Links.Result.NOT_DOCKED, "an undock with nothing docked");

            BodyHost others = BodyHost.spawn(player.serverLevel(), near, HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), UUID.randomUUID());
            others.setOldPosAndRot();
            helper.assertTrue(Docks.dock(player, others) == Links.Result.NOT_YOURS, "docked into someone else's Mech");
            others.discard();
            BodyHost small = frame(player, near, Bodies.preset(BuiltinBodies.DRONE));
            helper.assertTrue(Docks.dock(player, small) == Links.Result.WRONG_FRAME, "a Drone docked into a Drone");
            small.discard();
            BodyHost far = frame(player, player.position().add(12.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(Docks.dock(player, far) == Links.Result.FRAME_TOO_FAR, "docked from 12 blocks off");
            far.discard();
            // The reach is 2 blocks box to box since 2026-11-21 (row n1120b-dock-numbers; it was 3): two and a half is too far.
            BodyHost outside = frame(player, near, Bodies.preset(BuiltinBodies.MECH));
            outside.setPos(player.getBoundingBox().maxX + 2.5 + outside.getBbWidth() / 2.0, outside.getY(), outside.getZ());
            outside.setOldPosAndRot();
            helper.assertTrue(Docks.dock(player, outside) == Links.Result.FRAME_TOO_FAR, "docked from two and a half blocks off, box to box");
            // The "Can't: ..." says the gate's own numbers (dock-refusal-number): the gap it measured over the reach it allows.
            assertSaid(helper, player, Links.Result.FRAME_TOO_FAR, outside, "message.void_reclaimer.separate.dock_refused_far", "2.5", "2.0");
            outside.discard();

            BodyHost mech = frame(player, near, Bodies.preset(BuiltinBodies.MECH));
            mech.xo = mech.getX() - 0.5;
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.SPEEDS_DIFFER, "docked into a Mech going 10 blocks a second");
            // The most is a block a second since 2026-11-21 (it was 2).
            mech.xo = mech.getX() - 0.075;
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.SPEEDS_DIFFER, "docked into a Mech going a block and a half a second");
            assertSaid(helper, player, Links.Result.SPEEDS_DIFFER, mech, "message.void_reclaimer.separate.dock_refused_speed", "1.5", "1.0");
            mech.setOldPosAndRot();
            // The player's own speed, as the server sees it tick by tick: a block and a half in a tick is 30 blocks a second, and at least 7.5
            // over the five ticks the server keeps, whatever the player did before.
            Vec3 still = player.position();
            player.doTick();
            player.setPos(still.add(1.5, 0.0, 0.0));
            player.doTick();
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.SPEEDS_DIFFER, "docked going 30 blocks a second against a still Mech");
            player.setPos(still);
            for (int tick = 0; tick < 5; tick++) {
                player.doTick();
            }
            BodyData weak = Bodies.preset(BuiltinBodies.DRONE);
            helper.assertTrue(!BodyRules.coreRuns(Bodies.preview(weak, access).stats().coreTier(), Bodies.data(mech)), "the plain Drone's core runs a Mech, so this proves nothing");
            Bodies.store(player, weak);
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.CORE_TOO_WEAK, "a core that can't run the Mech docked");
            Bodies.store(player, droneMk3());
            mech.wear(Bodies.data(mech).withDocked(Bodies.preset(BuiltinBodies.DRONE)));
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.ONE_DOCK, "docked into a Mech holding a Drone");
            mech.wear(Bodies.data(mech).withDocked(null));
            player.addTag(TestEventListeners.REFUSE_DOCK);
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.CANCELLED && !mech.isRemoved(), "an addon could not stop the dock");
            player.removeTag(TestEventListeners.REFUSE_DOCK);
            ItemStack issued = new ItemStack(Items.IRON_INGOT);
            issued.set(com.voidreclaimer.registry.ModDataComponents.ISSUED.get(), com.voidreclaimer.body.IssuedParts.current(player));
            helper.assertTrue(com.voidreclaimer.body.IssuedParts.refusal(player, issued) == null, "an issued part is refused on the bare main body");
            // A dock left on the list by a body replaced around it (a debug reset) has nothing behind it, and does not stand in the way.
            player.setData(ModAttachments.LINK, Links.state(player).withDock(new LinkState.Dock(UUID.randomUUID(), 0L, 1f, 1f)));
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.DOCKED, "it did not dock once every rule held");
            helper.assertTrue(Links.state(player).docks().size() == 1 && Links.state(player).docks().get(0).frame().equals(mech.getUUID()), "the old dock stayed: " + Links.state(player).docks());
            helper.assertTrue(com.voidreclaimer.body.IssuedParts.refusal(player, issued) == BodyRules.Check.NOT_MAIN_BODY,
                    "an issued part could go on a frame with a body docked, and into a shell at the undock");

            BodyData whole = Bodies.data(player);
            BodyData.Mount core = whole.modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.CORE).findFirst().orElseThrow();
            helper.assertTrue(BodyRules.canInstallModule(Bodies.view(player), core, new ItemStack(ModItems.CORE_MK3.get())) == BodyRules.Check.DOCKED,
                    "the frame's core module could change with a body docked");
            helper.assertTrue(BodyRules.canInstallSection(Bodies.view(player), whole.coreSocket(), whole.core().copy()) == BodyRules.Check.DOCKED,
                    "the frame's core section could change with a body docked");
            // The Drone's Mk III core runs the two, but the Mech's own is a Mk II: what goes on the Mech stays within both.
            var view = Bodies.view(player);
            String utility = whole.sections().keySet().stream().filter(socket -> view.section(socket) != null && view.section(socket).mounts(ModuleKind.UTILITY) > 0)
                    .findFirst().orElseThrow();
            helper.assertTrue(view.stats().coreTier() == 3, "the two do not run on the Drone's Mk III core");
            helper.assertTrue(BodyRules.canInstallModule(view, new BodyData.Mount(utility, ModuleKind.UTILITY, 0), new ItemStack(ModItems.HULL_PLATING_MK2.get()))
                    == BodyRules.Check.TIER_TOO_HIGH, "a tier 3 module went on a Mech whose own core is a Mk II, to stay there at the undock");
            BodyHost second = frame(player, player.position().add(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(Docks.dock(player, second) == Links.Result.ONE_DOCK, "a docked body docked again");
            second.discard();
            player.addTag(TestEventListeners.REFUSE_DOCK);
            helper.assertTrue(Docks.undock(player) == Links.Result.CANCELLED && Bodies.data(player).docked() != null, "an addon could not stop the undock");
            player.removeTag(TestEventListeners.REFUSE_DOCK);
            helper.assertTrue(Docks.undock(player) == Links.Result.UNDOCKED, "it did not undock");
            if (player.serverLevel().getEntity(mech.getUUID()) instanceof BodyHost back) {
                back.discard();
            }
            TestPlayers.remove(player); // not left online for later batches (n1201d-docking-tests-leave-players)
            helper.succeed();
        });
    }

    private static final BlockPos KEY = new BlockPos(399_600, 300, 0);

    /**
     * The separation key (modular body PR 3): with no frame in reach, or only one that is too far or does not take a Drone, it does
     * nothing; near two Mechs it docks into the nearer, says no to one going too fast, and undocks again.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSeparationKeyDocksIntoTheNearestFrameAndUndocks(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, KEY, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, KEY.getX() + 0.5, KEY.getY(), KEY.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            Bodies.store(player, droneMk3());
            helper.assertTrue(SeparateBodyPayload.apply(player).isEmpty(), "the key did something with no frame near");
            BodyHost far = frame(player, player.position().add(12.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            BodyHost small = frame(player, player.position().add(-2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.DRONE));
            helper.assertTrue(SeparateBodyPayload.apply(player).isEmpty() && !far.isRemoved() && !small.isRemoved(),
                    "the key docked into a Mech 12 blocks off or into a Drone");
            BodyHost mech = frame(player, player.position().add(2.4, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            BodyHost nearer = frame(player, player.position().add(0.0, 0.0, 2.0), Bodies.preset(BuiltinBodies.MECH));
            UUID id = nearer.getUUID();
            nearer.xo = nearer.getX() - 0.5;
            helper.assertTrue(SeparateBodyPayload.apply(player).filter(Links.Result.SPEEDS_DIFFER::equals).isPresent(), "the key docked into a Mech going 10 blocks a second");
            // link dockgate reads the key's frame and the dock's own gate (n1120f-dock-readout).
            List<String> why = com.voidreclaimer.debug.DockGateReadout.lines(player);
            helper.assertTrue(why.get(1).equals("  frame " + id.toString().substring(0, 8) + ", the one the key picks")
                    && why.get(why.size() - 1).equals("  the gate: refused, speeds_differ"), "link dockgate read " + why);
            nearer.setOldPosAndRot();
            why = com.voidreclaimer.debug.DockGateReadout.lines(player);
            helper.assertTrue(why.get(why.size() - 1).equals("  the gate: would dock (an addon may still say no)"), "link dockgate read " + why);
            helper.assertTrue(SeparateBodyPayload.apply(player).filter(Links.Result.DOCKED::equals).isPresent(), "the key did not dock");
            helper.assertTrue(nearer.isRemoved() && !mech.isRemoved() && Links.state(player).docks().size() == 1
                    && Links.state(player).docks().get(0).frame().equals(id), "the key did not dock into the nearer Mech");
            helper.assertTrue(SeparateBodyPayload.apply(player).filter(Links.Result.UNDOCKED::equals).isPresent() && level.getEntity(id) instanceof BodyHost
                    && Bodies.data(player).docked() == null, "the key did not undock");
            if (level.getEntity(id) instanceof BodyHost back) {
                back.discard();
            }
            far.discard();
            small.discard();
            mech.discard();
            TestPlayers.remove(player); // not left online for later batches (n1201d-docking-tests-leave-players)
            helper.succeed();
        });
    }

    private static final BlockPos CLICK = new BlockPos(399_800, 300, 0);

    /**
     * A right-click on a parked body of the player's climbs into it, a Mech whose chassis would take the Drone flown and a Drone alike, and
     * says so; from beside it the separation key docks still. The Repair Arm made active and a name tag in the hand keep the click for
     * themselves ({@code #void_reclaimer:shell_tools}), and what Jade is sent for the owner names both ways in.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRightClickClimbsIntoAParkedBodyAndTheKeyDocks(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, CLICK, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, CLICK.getX() + 0.5, CLICK.getY(), CLICK.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BodyData drone = droneMk3();
            Bodies.store(player, drone);
            BodyHost small = frame(player, player.position().add(-2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.DRONE));
            BodyHost mech = frame(player, player.position().add(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(small.usedByHand(player) && mech.usedByHand(player), "a parked body does not take a right-click");
            CompoundTag told = new CompoundTag();
            com.voidreclaimer.link.ParkedBodyLines.write(told, player, mech);
            CompoundTag smallTold = new CompoundTag();
            com.voidreclaimer.link.ParkedBodyLines.write(smallTold, player, small);
            helper.assertTrue(com.voidreclaimer.link.ParkedBodyLines.lines(told).size() == 2 && com.voidreclaimer.link.ParkedBodyLines.lines(smallTold).size() == 1,
                    "Jade is not told of the climb at both and of the dock at the Mech alone: " + told + ", " + smallTold);

            var view = Bodies.view(player);
            String socket = drone.sections().keySet().stream().filter(each -> view.section(each) != null && view.section(each).mounts(ModuleKind.TOOL) > 0)
                    .findFirst().orElseThrow();
            BodyData.Mount arm = new BodyData.Mount(socket, ModuleKind.TOOL, 0);
            Bodies.store(player, drone.withModule(arm, new ItemStack(ModItems.REPAIR_ARM.get())));
            Bodies.store(player, Bodies.data(player).withActiveTool(Bodies.view(player).toolMounts().indexOf(arm)));
            helper.assertTrue(Bodies.activeTool(player).is(ModItems.REPAIR_ARM.get()), "the Repair Arm is not the active tool");
            helper.assertTrue(!mech.usedByHand(player), "a right-click with the Repair Arm active climbs instead of mending");
            Bodies.store(player, drone);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NAME_TAG));
            helper.assertTrue(!mech.usedByHand(player), "a right-click with a name tag climbs instead of naming");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);

            UUID id = mech.getUUID();
            List<net.minecraft.network.protocol.Packet<?>> sent = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            mech.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            TestPlayers.stopRecording(player);
            helper.assertTrue(mech.isRemoved() && Bodies.data(player).docked() == null && Bodies.chassisKey(Bodies.data(player)).filter(BuiltinBodies.MECH::equals).isPresent()
                    && !Links.state(player).linked() && Links.state(player).docks().isEmpty(), "the right-click did not climb into the Mech");
            helper.assertTrue(sent.size() == 1 && sent.get(0) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket said && said.overlay()
                    && said.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                    && words.getKey().equals("message.void_reclaimer.climb.done"), "the climb said " + sent);
            BodyHost left = level.getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(8.0), host -> host != small && !host.isRemoved()).get(0);
            left.setOldPosAndRot();
            left.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(left.isRemoved() && Bodies.data(player).equals(drone), "the right-click did not climb back into the Drone");

            BodyHost parked = level.getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(8.0), host -> host != small && !host.isRemoved()).get(0);
            parked.setOldPosAndRot();
            UUID frame = parked.getUUID();
            helper.assertTrue(!frame.equals(id) && SeparateBodyPayload.apply(player).equals(Optional.of(Links.Result.DOCKED)) && Links.state(player).docks().get(0).frame().equals(frame),
                    "the key from beside the Mech did not dock the Drone into it");
            helper.assertTrue(SeparateBodyPayload.apply(player).equals(Optional.of(Links.Result.UNDOCKED)), "the key did not undock");
            if (level.getEntity(frame) instanceof BodyHost back) {
                back.discard();
            }
            small.discard();
            TestPlayers.remove(player); // not left online for later batches (n1201d-docking-tests-leave-players)
            helper.succeed();
        });
    }

    private static final BlockPos LOST = new BlockPos(398_800, 300, 0);

    /** A docked body that is lost for good (a black hole's edge) goes with its frame: the new starter body has nothing docked, and no dock waits. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDockedBodyLostForGoodLeavesNoDock(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, LOST, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, LOST.getX() + 0.5, LOST.getY(), LOST.getZ() + 0.5);
            Bodies.store(player, droneMk3());
            BodyHost mech = frame(player, player.position().add(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.DOCKED, "it did not dock");
            TestPlayers.endSpawnProtection(player);
            player.hurt(player.serverLevel().damageSources().source(com.voidreclaimer.registry.ModDamageTypes.BLACK_HOLE), Float.MAX_VALUE);
            helper.assertTrue(player.isDeadOrDying(), "the player is not dead");
            helper.assertTrue(Links.state(player).docks().isEmpty() && Bodies.data(player).docked() == null, "a dock outlived the body: " + Links.state(player).docks());
            helper.assertTrue(Links.state(player).known(mech.getUUID()).filter(LinkState.KnownShell::gone).isPresent(), "the frame lost with the body is on the list again");
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static final BlockPos ESCAPE = new BlockPos(399_200, 300, 0);

    /**
     * The escape pod: a Drone docked in its Mech dies, and gets out alive with its own health, charge and rows, while the Mech is a wreck
     * where the two died, under its own id and row, with the row the Drone does not open and every part of the Mech. No new starter body.
     * Addons are told with an {@code Undock} first, while the Drone is still docked and before it is thrown clear, and a listener that
     * cancels it (the test listener, for a player tagged {@code vr_test_refuse_dock}) neither stops the escape nor makes it read cancelled
     * (known issue L75).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDockedBodyGetsOutAliveAndLeavesItsFrameAWreck(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, ESCAPE, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, ESCAPE.getX() + 0.5, ESCAPE.getY(), ESCAPE.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BodyData drone = droneMk3();
            Bodies.store(player, drone);
            player.setHealth(player.getMaxHealth() * 0.5f);
            float droneHealth = player.getHealth();
            float power = player.getData(ModAttachments.ENERGY).energy();
            int open = Bodies.preview(drone, player.registryAccess()).stats().inventorySlots();
            BodyHost mech = frame(player, player.position().add(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            UUID id = mech.getUUID();
            int row = row(player, id);
            Item core = Bodies.data(mech).core().getItem();
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.DOCKED, "it did not dock");
            BodyData whole = Bodies.data(player);
            Bodies.store(player, whole.withPending(List.of()));
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            player.getInventory().setItem(open, new ItemStack(Items.GOLD_INGOT, 3));
            // An addon that would keep the body docked: an escape is not its to call off.
            player.addTag(TestEventListeners.REFUSE_DOCK);
            TestEventListeners.ESCAPE_UNDOCKS.remove(player.getUUID());

            TestPlayers.endSpawnProtection(player);
            player.hurt(level.damageSources().generic(), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive(), "the Drone did not get out alive");
            helper.assertTrue(Bodies.data(player).equals(drone), "the player is not the Drone it docked as");
            helper.assertTrue(close(player.getHealth(), droneHealth) && close(player.getData(ModAttachments.ENERGY).energy(), power),
                    "the Drone has health " + player.getHealth() + " for " + droneHealth + " and charge " + player.getData(ModAttachments.ENERGY).energy() + " for " + power);
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 7 && player.getInventory().countItem(Items.GOLD_INGOT) == 0,
                    "the Drone's rows: " + player.getInventory().countItem(Items.DIAMOND) + " diamonds, " + player.getInventory().countItem(Items.GOLD_INGOT) + " gold");
            helper.assertTrue(level.getEntity(id) instanceof BodyHost, "no frame is left where the two died");
            BodyHost wreck = (BodyHost) level.getEntity(id);
            helper.assertTrue(wreck.role() == HostRole.WRECK && player.getUUID().equals(wreck.owner()), "the frame is left a " + wreck.role() + ", not a wreck of the player's");
            helper.assertTrue(holds(wreck, Items.GOLD_INGOT) == 3 && holds(wreck, core) >= 1, "the wreck holds " + holds(wreck, Items.GOLD_INGOT) + " of 3 gold, or not the Mech's core");
            LinkState state = Links.state(player);
            helper.assertTrue(state.docks().isEmpty() && row(player, id) == row
                    && state.known(id).filter(known -> known.wrecked() && known.epoch() == wreck.epoch()).isPresent(), "the list: " + state.known(id) + ", docks " + state.docks());
            helper.assertTrue(state.outbox(id).filter(outbox -> outbox.made() && outbox.epoch() == wreck.epoch()).isPresent(), "the outbox does not hold the wreck as made");
            helper.assertTrue(player.getDeltaMovement().length() > 0.2, "the Drone was not thrown clear: " + player.getDeltaMovement());
            helper.assertTrue(TestEventListeners.DOCK_EVENTS.getOrDefault(player.getUUID(), List.of())
                    .equals(List.of("dock " + id, "docked " + id, "undock-escape " + id, "escaped " + id)), "the events: " + TestEventListeners.DOCK_EVENTS.get(player.getUUID()));
            helper.assertTrue("docked true, moving false, cancelled false".equals(TestEventListeners.ESCAPE_UNDOCKS.get(player.getUUID())),
                    "the escape's undock was not told before anything changed, or read cancelled: " + TestEventListeners.ESCAPE_UNDOCKS.get(player.getUUID()));
            wreck.discard();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static final BlockPos ESCAPE_CALLED_OFF = new BlockPos(399_400, 300, 0);

    /**
     * An addon stops the escape pod as {@code BodyDockEvent} tells it to: it calls off the death at the highest priority (the test listener,
     * for a player tagged {@code vr_test_call_off_death}, registered after the mod's own as an addon's is). Ours at HIGH never hear of it,
     * so nothing of an escape happens: no {@code Undock} or {@code Undocked}, no wreck, and the Drone stays docked in its Mech, alive with
     * its items where they were (row {@code n1203s-escape-veto}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonAtHighestStopsAnEscape(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, ESCAPE_CALLED_OFF, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, ESCAPE_CALLED_OFF.getX() + 0.5, ESCAPE_CALLED_OFF.getY(), ESCAPE_CALLED_OFF.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BodyData drone = droneMk3();
            Bodies.store(player, drone);
            int open = Bodies.preview(drone, player.registryAccess()).stats().inventorySlots();
            BodyHost mech = frame(player, player.position().add(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            UUID id = mech.getUUID();
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.DOCKED, "it did not dock");
            BodyData whole = Bodies.data(player);
            player.getInventory().setItem(open, new ItemStack(Items.GOLD_INGOT, 3));
            player.addTag(TestEventListeners.CALL_OFF_DEATH);
            TestEventListeners.DEATHS_CALLED_OFF.remove(player.getUUID());
            TestEventListeners.ESCAPE_UNDOCKS.remove(player.getUUID());

            TestPlayers.endSpawnProtection(player);
            player.hurt(level.damageSources().generic(), Float.MAX_VALUE);
            helper.assertTrue(TestEventListeners.DEATHS_CALLED_OFF.contains(player.getUUID()), "the addon at the highest priority never heard of the death");
            helper.assertTrue(player.isAlive(), "the death the addon called off went on");
            helper.assertTrue(TestEventListeners.DOCK_EVENTS.getOrDefault(player.getUUID(), List.of()).equals(List.of("dock " + id, "docked " + id))
                            && !TestEventListeners.ESCAPE_UNDOCKS.containsKey(player.getUUID()),
                    "an escape was told though the addon called off the death: " + TestEventListeners.DOCK_EVENTS.get(player.getUUID()));
            helper.assertTrue(Bodies.data(player).equals(whole), "the body is no longer the two docked: " + Bodies.data(player).docked());
            LinkState state = Links.state(player);
            helper.assertTrue(state.docks().size() == 1 && state.docks().get(0).frame().equals(id), "the dock is gone: " + state.docks());
            helper.assertTrue(level.getEntity(id) == null && state.outbox(id).isEmpty(), "the frame was put back in the world, or a wreck of it");
            helper.assertTrue(state.known(id).filter(LinkState.KnownShell::wrecked).isEmpty(), "the frame's row reads a wreck: " + state.known(id));
            helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 3, "the frame's row of the inventory left the body");
            player.removeTag(TestEventListeners.CALL_OFF_DEATH);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static final BlockPos MOVING_DECK = new BlockPos(396_600, 230, 6_000);
    private static final BlockPos THROWING_DECK = new BlockPos(396_600, 230, 6_400);
    private static final BlockPos MECH_DECK = new BlockPos(1_621_000, 230, 6_000);

    /** The decks of {@link #aFrameUndockedOnAMovingDeckStaysParkedWhereTheTwoStood} and its neighbour, taken down even after a failure. */
    @AfterBatch(batch = "dock_moving_deck")
    public static void afterMovingDeck(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        HeldDecks.removeShipsNear(space, MOVING_DECK, 64.0);
        HeldDecks.removeShipsNear(space, THROWING_DECK, 64.0);
        HeldDecks.removeShipsNear(space, MECH_DECK, 64.0);
    }

    /**
     * Known issue L76: a Mech docks into its skiff parked on a tilted deck that drifts and spins, rides it parked, and undocks there. The
     * two take the skiff's place at its speed over the deck, which is none: they ride where it stood, not sliding at the deck's speed
     * backwards. The skiff is put back parked in the deck's frame where the two stood, pointing the same way in it, and stays there as the
     * deck goes on. It takes the two's speed over the deck no faster than a dock's speeds may differ, and brings in what they brought into
     * their hold, not a claim's speed into the deck (the reviewer of {@code undock-moving-deck}).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "dock_moving_deck")
    public static void aFrameUndockedOnAMovingDeckStaysParkedWhereTheTwoStood(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, MOVING_DECK, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, MOVING_DECK, 14, new Quaterniond().rotateX(Math.toRadians(20)).rotateY(Math.toRadians(35)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -10), 24));
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(2.0, 0.0, 2.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Bodies.store(player, mechMk3());
                // Thrusters off, as a parked body has them: on, the rule lets the two go to fly.
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player,
                        new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS));
                BodyHost skiff = frame(player, at, TestBodies.of(helper, TestBodies.SKIFF, true));
                UUID id = skiff.getUUID();
                Holds.decide(skiff);
                Hold parked = Holds.of(skiff);
                BodyHost[] back = {null};
                Runnable tidy = () -> {
                    if (back[0] != null) {
                        back[0].discard();
                    }
                    if (!skiff.isRemoved()) {
                        skiff.discard();
                    }
                    Holds.release(player);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    deck.remove(space);
                };
                if (parked == null || !parked.big() || !parked.ship.equals(deck.ship().getUniqueId())) {
                    tidy.run();
                    helper.fail("the skiff is not parked on the deck");
                    return;
                }
                var generator = HeldDecks.generatorAboard(space, deck);
                double[] worst = {0.0, 0.0};
                Vec3[] stood = {null, null};
                java.util.function.IntConsumer step = tick -> {
                    if (generator != null && tick % 40 == 0) {
                        generator.energy().receiveEnergy(generator.energyCapacity(), false);
                    }
                    if (Holds.isHeld(player)) {
                        Holds.decide(player);
                        Holds.travel(player);
                    }
                    if (stood[0] != null && back[0] == null && Holds.of(player) != null) {
                        worst[0] = Math.max(worst[0], Holds.of(player).feet.distanceTo(stood[0]));
                    }
                    if (back[0] != null && stood[1] != null) {
                        worst[1] = Math.max(worst[1], deck.ship().logicalPose().transformPositionInverse(back[0].position()).distanceTo(stood[1]));
                    }
                };
                // The deck moves before the dock: the skiff rides it parked, and the two take its place on a moving deck.
                HeldDecks.setMoving(deck, 0.3, new Vec3(4.0, 0.0, 2.0));
                Vec3 deckFrom = deck.world(deck.top());
                Quaterniond turnFrom = new Quaterniond(deck.ship().logicalPose().orientation());
                HeldPlayerGameTests.tick(helper, 0, 10, step, () -> {
                    // Beside it, and no speed between them: a real player's would be the deck's too (the speed check is not this test's).
                    player.teleportTo(skiff.getX(), skiff.getY(), skiff.getZ());
                    skiff.setOldPosAndRot();
                    Links.Result docked = Docks.dock(player, skiff);
                    Hold two = Holds.of(player);
                    if (docked != Links.Result.DOCKED || two == null || !two.big()) {
                        tidy.run();
                        helper.fail("the Mech did not dock into the skiff parked on the moving deck: " + docked + ", the two parked " + (two != null && two.big()));
                        return;
                    }
                    stood[0] = two.feet;
                    double dockSpeed = two.velocity.length();
                    HeldPlayerGameTests.tick(helper, 0, 20, step, () -> {
                        Hold riding = Holds.of(player);
                        stood[1] = riding == null ? null : riding.feet;
                        float yaw = riding == null ? Float.NaN : riding.yaw;
                        // Read now: undocked, the Mech's hold is of one box.
                        boolean ridingParked = riding != null && riding.big();
                        double most = com.voidreclaimer.Config.LINK_DOCK_MOST_SPEED.get() / 20.0;
                        // A fast claim into the deck as the Mech undocks: the frame takes no more of it than a dock allows, and brings in only
                        // what the two brought into their hold.
                        double twoEntered = riding == null ? Double.NaN : riding.enteredDown();
                        if (riding != null) {
                            riding.velocity = new Vec3(0.0, -0.6, 0.0);
                        }
                        Links.Result undocked = Docks.undock(player);
                        back[0] = space.getEntity(id) instanceof BodyHost host ? host : null;
                        Hold taken = back[0] == null ? null : Holds.of(back[0]);
                        double takenSpeed = taken == null ? Double.NaN : taken.velocity.length();
                        Vec3 takenBrought = taken == null ? null : taken.brought();
                        double takenEntered = taken == null ? Double.NaN : taken.enteredDown();
                        HeldPlayerGameTests.tick(helper, 0, 40, step, () -> {
                            try {
                                Hold frameHold = back[0] == null ? null : Holds.of(back[0]);
                                double moved = deck.world(deck.top()).distanceTo(deckFrom);
                                double turned = HeldDecks.turnedSince(deck, turnFrom);
                                String facts = String.format(java.util.Locale.ROOT, "docked at %.4f a tick over the deck, %.4f blocks off the skiff's place at "
                                        + "worst; undocked %s, riding parked %s; the skiff back %s, held %s, on the deck %s, parked %s, yaw %.2f in the frame for the "
                                        + "two's %.2f, %.4f blocks off where the two stood at worst and %.4f now, its speed over the deck %.4f; taken at %.4f a tick "
                                        + "(most %.4f), bringing in %s and %.4f down (the two's %.4f); the deck moved %.2f blocks and turned %.1f degrees", dockSpeed,
                                        worst[0], undocked, ridingParked, back[0] != null, frameHold != null,
                                        frameHold != null && frameHold.ship.equals(deck.ship().getUniqueId()), frameHold != null && frameHold.big(),
                                        frameHold == null ? Float.NaN : frameHold.yaw, yaw, worst[1],
                                        frameHold == null || stood[1] == null ? Double.NaN : frameHold.feet.distanceTo(stood[1]),
                                        frameHold == null ? Double.NaN : frameHold.velocity.length(), takenSpeed, most, takenBrought, takenEntered, twoEntered,
                                        moved, turned);
                                VoidReclaimer.LOGGER.info("DOCK moving deck: {}", facts);
                                helper.assertTrue(moved > 5.0 && turned > 20.0, "the deck hardly moved, so this proves nothing: " + facts);
                                helper.assertTrue(dockSpeed < 0.01 && worst[0] < 0.05, "the two did not ride where the skiff stood on the moving deck: " + facts);
                                helper.assertTrue(undocked == Links.Result.UNDOCKED && back[0] != null && stood[1] != null && ridingParked,
                                        "the Mech did not undock from the skiff parked on the deck: " + facts);
                                helper.assertTrue(frameHold != null && frameHold.ship.equals(deck.ship().getUniqueId()) && frameHold.big(),
                                        "the skiff was not put back parked on the deck: " + facts);
                                helper.assertTrue(Math.abs(frameHold.yaw - yaw) < 0.5f, "the skiff does not point where the two pointed on the deck: " + facts);
                                helper.assertTrue(worst[1] < 0.05 && frameHold.velocity.length() < 0.01,
                                        "the skiff did not stay where the two stood as the deck went on: " + facts);
                                helper.assertTrue(takenSpeed <= most + 1.0E-9, "the skiff took the claim's speed, faster than a dock allows: " + facts);
                                helper.assertTrue(Vec3.ZERO.equals(takenBrought) && takenEntered == Math.max(0.0, twoEntered),
                                        "the skiff brings in more than the two brought into their hold: " + facts);
                                helper.succeed();
                            } finally {
                                tidy.run();
                            }
                        });
                    });
                });
            });
        });
    }

    /**
     * Known issue L76, for a frame held as one box: a Drone docks into its Mech standing on a deck that drifts at 4.5 blocks a second, rides it
     * till it stands at rest there, and undocks. The Mech stands on the deck at once, exactly where the two stood (the owner's answer to row
     * n1221r-q-undock-mech-lag), and still. Before, the rule took it a tick later, a tick of the deck's travel behind: 3 blocks at 60 a
     * second, and in a cabin into its rear wall.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "dock_moving_deck")
    public static void aMechUndockedOnAMovingDeckStaysWhereItWasLeft(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, MECH_DECK, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, MECH_DECK, 14, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -10), 24));
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(2.0, 0.0, 2.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Bodies.store(player, droneMk3());
                // Thrusters off: on, the rule lets the two, and the Drone after them, go to fly.
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player,
                        new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS));
                BodyHost mech = frame(player, at, Bodies.preset(BuiltinBodies.MECH));
                UUID id = mech.getUUID();
                Holds.decide(mech);
                UUID ship = deck.ship().getUniqueId();
                var generator = HeldDecks.generatorAboard(space, deck);
                Runnable tidy = () -> {
                    if (space.getEntity(id) != null) {
                        space.getEntity(id).discard();
                    }
                    Holds.release(player);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    deck.remove(space);
                };
                java.util.function.IntConsumer step = tick -> {
                    if (generator != null) {
                        generator.energy().receiveEnergy(generator.energyCapacity(), false);
                    }
                    // The rule and the move a client would run: a test player's own tick posts neither.
                    Holds.decide(player);
                    if (Holds.isHeld(player)) {
                        Holds.travel(player);
                    }
                };
                java.util.function.Function<net.minecraft.world.entity.Entity, Vec3> onDeck =
                        body -> deck.ship().logicalPose().transformPositionInverse(body.position()).subtract(deck.top());
                HeldDecks.setMoving(deck, 0.0, new Vec3(4.0, 0.0, 2.0));
                Vec3 deckFrom = deck.world(deck.top());
                HeldPlayerGameTests.tick(helper, 0, 10, step, () -> {
                    boolean stood = Holds.of(mech) != null && !Holds.of(mech).big() && ship.equals(Holds.of(mech).ship);
                    player.teleportTo(mech.getX(), mech.getY(), mech.getZ());
                    mech.setOldPosAndRot();
                    Links.Result docked = Docks.dock(player, mech);
                    Vec3 dockedAt = onDeck.apply(player);
                    HeldPlayerGameTests.tick(helper, 0, 30, step, () -> {
                        Hold two = Holds.of(player);
                        boolean riding = two != null && !two.big() && ship.equals(two.ship) && two.grounded;
                        // Along the deck: a standing body keeps a tick of the pull downward.
                        double ridingSpeed = two == null ? Double.NaN : Math.hypot(two.velocity.x, two.velocity.z);
                        // Where the two stand in the deck's own frame: a place in the world is a tick behind the deck until the next tick.
                        Vec3 rodeTo = two == null ? onDeck.apply(player) : two.feet.subtract(deck.top());
                        Links.Result undocked = Docks.undock(player);
                        BodyHost back = space.getEntity(id) instanceof BodyHost host ? host : null;
                        Vec3 left = back == null ? null : rodeTo;
                        Hold atOnce = back == null ? null : Holds.of(back);
                        boolean stoodAtOnce = atOnce != null && !atOnce.big() && ship.equals(atOnce.ship);
                        Vec3 playerLeft = onDeck.apply(player);
                        boolean playerHeld = Holds.isHeld(player);
                        Vec3[] early = {null};
                        HeldPlayerGameTests.tick(helper, 0, 40, tick -> {
                            step.accept(tick);
                            if (tick == 3 && back != null) {
                                early[0] = onDeck.apply(back);
                            }
                        }, () -> {
                            Hold hold = back == null ? null : Holds.of(back);
                            double off = left == null ? Double.NaN : onDeck.apply(back).distanceTo(left);
                            double slid = early[0] == null ? Double.NaN : onDeck.apply(back).distanceTo(early[0]);
                            double aTick = Math.hypot(4.0, 2.0) / 20.0;
                            double moved = deck.world(deck.top()).distanceTo(deckFrom);
                            String facts = String.format(java.util.Locale.ROOT, "the Mech stood held as one box %s; docked %s at %s on the deck; the two "
                                    + "held standing %s at %.4f a tick, at %s; undocked %s, the Mech back %s, held at once %s, left at %s, 40 ticks on held %s, on the deck %s, "
                                    + "%.4f blocks from there (a tick of the deck is %.4f), %.4f of it after the third tick; the Drone held at once %s, then %s, %.4f blocks from where it was; the deck moved %.2f", stood,
                                    docked, dockedAt, riding, ridingSpeed, rodeTo, undocked, back != null, stoodAtOnce, left, hold != null,
                                    hold != null && ship.equals(hold.ship), off, aTick, slid, playerHeld, Holds.isHeld(player),
                                    onDeck.apply(player).distanceTo(playerLeft), moved);
                            VoidReclaimer.LOGGER.info("DOCK Mech on a moving deck: {}", facts);
                            tidy.run();
                            helper.assertTrue(moved > 10.0, "the deck hardly moved, so this proves nothing: " + facts);
                            helper.assertTrue(stood && docked == Links.Result.DOCKED && riding && ridingSpeed < 0.01,
                                    "the two do not stand at rest on the deck before the undock: " + facts);
                            helper.assertTrue(undocked == Links.Result.UNDOCKED && back != null, "the Drone did not undock: " + facts);
                            helper.assertTrue(stoodAtOnce && hold != null && ship.equals(hold.ship) && off < 0.03 && slid < 0.01,
                                    "the Mech did not stay where it was left on the deck: " + facts);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * The reviewer of {@code undock-moving-deck}: a hold listener that throws, told in the middle of a dock or an undock on a deck, doubles
     * nothing. Docked with the player's own {@code Enter} throwing, the two are one body, free, and the skiff gone; undocked with the
     * skiff's {@code Enter} throwing, there is one skiff, free and bare, in the outbox and the world, the player is the Mech alone with
     * no dock left, and a second undock finds nothing docked.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "dock_moving_deck")
    public static void aHoldListenerThatThrowsMidDockDoublesNothing(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, THROWING_DECK, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, THROWING_DECK, 14, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -10), 24));
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(2.0, 0.0, 2.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                BodyData mech = mechMk3();
                Bodies.store(player, mech);
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player,
                        new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS));
                BodyHost skiff = frame(player, at, TestBodies.of(helper, TestBodies.SKIFF, true));
                UUID id = skiff.getUUID();
                java.util.function.Supplier<List<BodyHost>> frames = () -> space.getEntitiesOfClass(BodyHost.class,
                        new net.minecraft.world.phys.AABB(THROWING_DECK).inflate(40.0), host -> !host.isRemoved() && player.getUUID().equals(host.owner()));
                try {
                    Holds.decide(skiff);
                    skiff.setOldPosAndRot();
                    helper.assertTrue(Holds.of(skiff) != null && Holds.of(skiff).big(), "the skiff is not parked on the deck");

                    player.addTag(TestEventListeners.THROW_HOLD);
                    Links.Result docked = Docks.dock(player, skiff);
                    player.removeTag(TestEventListeners.THROW_HOLD);
                    helper.assertTrue(docked == Links.Result.DOCKED && skiff.isRemoved() && frames.get().isEmpty() && !Holds.isHeld(player)
                                    && Bodies.data(player).docked() != null && Links.state(player).docks().size() == 1,
                            "with the player's hold listener throwing, the dock was not one body, free: " + docked + ", frames " + frames.get().size()
                                    + ", held " + Holds.isHeld(player));
                    helper.assertTrue(Docks.undock(player) == Links.Result.UNDOCKED && frames.get().size() == 1, "the free two did not undock into one skiff");

                    // Parked again, and docked again, parked: then the skiff's own Enter throws as the undock parks it.
                    BodyHost again = (BodyHost) space.getEntity(id);
                    Holds.decide(again);
                    again.setOldPosAndRot();
                    player.teleportTo(again.getX(), again.getY(), again.getZ());
                    helper.assertTrue(Docks.dock(player, again) == Links.Result.DOCKED && Holds.of(player) != null && Holds.of(player).big(),
                            "the Mech did not dock into the skiff parked again");
                    player.addTag(TestEventListeners.THROW_SHELL_HOLD);
                    Links.Result undocked = Docks.undock(player);
                    player.removeTag(TestEventListeners.THROW_SHELL_HOLD);
                    List<BodyHost> after = frames.get();
                    BodyHost back = after.isEmpty() ? null : after.get(0);
                    helper.assertTrue(undocked == Links.Result.UNDOCKED && after.size() == 1 && back.getUUID().equals(id) && !Holds.isHeld(back),
                            "with the skiff's hold listener throwing, the undock did not leave one skiff, free: " + undocked + ", frames " + after.size());
                    helper.assertTrue(Bodies.data(player).equals(mech) && Bodies.data(back).docked() == null
                                    && Bodies.chassisKey(Bodies.data(back)).filter(TestBodies.SKIFF::equals).isPresent()
                                    && Links.state(player).docks().isEmpty() && Links.state(player).outbox(id).isPresent(),
                            "the undock was left half done: the player wears a Mech alone " + Bodies.data(player).equals(mech) + ", the skiff holds a body "
                                    + (Bodies.data(back).docked() != null) + ", docks " + Links.state(player).docks());
                    helper.assertTrue(Docks.undock(player) == Links.Result.NOT_DOCKED && frames.get().size() == 1, "a second undock made a second skiff");
                    helper.succeed();
                } finally {
                    player.removeTag(TestEventListeners.THROW_HOLD);
                    player.removeTag(TestEventListeners.THROW_SHELL_HOLD);
                    frames.get().forEach(BodyHost::discard);
                    Holds.release(player);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
            });
        });
    }

    /** A Mech with a Mk III core: its core runs a skiff's parts. */
    private static BodyData mechMk3() {
        BodyData mech = Bodies.preset(BuiltinBodies.MECH, true);
        BodyData.Mount core = mech.modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.CORE).findFirst().orElseThrow();
        return mech.withModule(core, new ItemStack(ModItems.CORE_MK3.get()));
    }

    private static final UUID CRASH_PLAYER = new UUID(0x7E57L, 0xD0C5L);
    private static final UUID CRASH_FIRST = new UUID(0x7E57L, 0xD0C6L);
    private static final UUID CRASH_SECOND = new UUID(0x7E57L, 0xD0C7L);
    private static final BlockPos CRASH_SPOT = new BlockPos(401_000, 300, 0);
    private static final TetherData CRASH_TETHER = TetherData.NONE.withClip(GlobalPos.of(com.voidreclaimer.space.ModDimensions.DEEP_SPACE, CRASH_SPOT.offset(30, 0, 0)))
            .withTeleportReadyAt(7_000L);

    /**
     * Two Mechs on disk. The Drone docks into the first and leaves it with a row of gold, then docks into the second, which held emeralds,
     * and the game crashes: the first comes back from the outbox with the gold, the second's old copy gives way, and every item is there once.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDockAndAnUndockOutliveACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, CRASH_SPOT, 2, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, CRASH_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, CRASH_SPOT.getX() + 0.5, CRASH_SPOT.getY(), CRASH_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.hasChangedDimension();
            player.getInventory().clearContent();
            BodyData drone = droneMk3();
            Bodies.store(player, drone);
            int open = Bodies.preview(drone, player.registryAccess()).stats().inventorySlots();
            BodyHost first = BodyHost.spawnWithId(space, player.position().add(2.0, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID(), CRASH_FIRST);
            BodyHost second = BodyHost.spawnWithId(space, player.position().add(-12.0, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID(), CRASH_SECOND);
            ListTag emeralds = new ListTag();
            emeralds.add(slotted(player, new ItemStack(Items.EMERALD, 5), open));
            second.setItems(emeralds);
            second.setData(ModAttachments.TETHER, CRASH_TETHER);
            ListTag effects = new ListTag();
            effects.add(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2_400, 1).save());
            second.setEffects(effects);
            first.setOldPosAndRot();
            second.setOldPosAndRot();
            player.server.saveEverything(true, true, true);

            helper.assertTrue(Docks.dock(player, first) == Links.Result.DOCKED, "it did not dock into the first");
            player.getInventory().setItem(open, new ItemStack(Items.GOLD_INGOT, 3));
            helper.assertTrue(Docks.undock(player) == Links.Result.UNDOCKED, "it did not undock from the first");
            player.teleportTo(space, second.getX() + 2.0, second.getY(), second.getZ(), 0f, 0f);
            helper.assertTrue(Docks.dock(player, second) == Links.Result.DOCKED, "it did not dock into the second");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDockAndAnUndockOutliveACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, CRASH_PLAYER);
        BodyData whole = Bodies.data(player);
        LinkState state = Links.state(player);
        helper.assertTrue(whole.docked() != null && Bodies.chassisKey(whole).filter(BuiltinBodies.MECH::equals).isPresent(), "the player is not docked in a Mech");
        helper.assertTrue(state.docks().size() == 1 && state.docks().get(0).frame().equals(CRASH_SECOND), "the dock is not the second Mech's: " + state.docks());
        helper.assertTrue(waiting(whole, Items.EMERALD) == 5 && waiting(whole, Items.GOLD_INGOT) == 0 && player.getInventory().countItem(Items.GOLD_INGOT) == 0,
                "the player holds " + waiting(whole, Items.EMERALD) + " emeralds and " + (waiting(whole, Items.GOLD_INGOT) + player.getInventory().countItem(Items.GOLD_INGOT)) + " gold");
        helper.assertTrue(state.known(CRASH_SECOND).filter(LinkState.KnownShell::gone).isPresent(), "the second Mech's row does not say gone");
        helper.assertTrue(state.docks().get(0).frameTether().equals(CRASH_TETHER) && effectIds(state.docks().get(0).frameEffects()).equals(List.of("minecraft:speed")),
                "the dock did not keep the second Mech's tether and effects through the crash: " + state.docks().get(0).frameTether() + ", " + state.docks().get(0).frameEffects());
        TestAreas.inEntityTickingArea(helper, CRASH_SPOT, 2, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(CRASH_FIRST) instanceof BodyHost first && !first.isRemoved()
                        && Links.state(player).known(CRASH_FIRST).filter(known -> known.epoch() == first.epoch()).isPresent(), "the first Mech is not back at its row's link number"))
                .thenExecuteAfter(60, () -> {
                    BodyHost first = (BodyHost) space.getEntity(CRASH_FIRST);
                    int gold = holds(first, Items.GOLD_INGOT);
                    boolean secondGone = !(space.getEntity(CRASH_SECOND) instanceof BodyHost second) || second.isRemoved();
                    first.discard();
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertTrue(gold == 3, "the first Mech holds " + gold + " of 3 gold");
                    helper.assertTrue(secondGone, "the second Mech's old copy is still here, with what it carried");
                    helper.succeed();
                }));
    }

    private static final UUID ESCAPE_PLAYER = new UUID(0x7E57L, 0xD0C8L);
    private static final UUID ESCAPE_FRAME = new UUID(0x7E57L, 0xD0C9L);
    private static final BlockPos ESCAPE_SPOT = new BlockPos(403_000, 300, 0);

    /**
     * A Mech on disk with gold in it. The Drone docks into it, the two die and the Drone gets out, and the game crashes before the chunk is
     * saved: the Mech comes back from the outbox as the wreck it was made, with the gold, and its copy on disk, a whole shell, gives way.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEscapeOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, ESCAPE_SPOT, 2, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, ESCAPE_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, ESCAPE_SPOT.getX() + 0.5, ESCAPE_SPOT.getY(), ESCAPE_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.hasChangedDimension();
            player.getInventory().clearContent();
            BodyData drone = droneMk3();
            Bodies.store(player, drone);
            int open = Bodies.preview(drone, player.registryAccess()).stats().inventorySlots();
            BodyHost mech = BodyHost.spawnWithId(space, player.position().add(2.0, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID(), ESCAPE_FRAME);
            ListTag gold = new ListTag();
            gold.add(slotted(player, new ItemStack(Items.GOLD_INGOT, 3), open));
            mech.setItems(gold);
            mech.setOldPosAndRot();
            player.server.saveEverything(true, true, true);

            helper.assertTrue(Docks.dock(player, mech) == Links.Result.DOCKED, "it did not dock");
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 1));
            TestPlayers.endSpawnProtection(player);
            player.hurt(space.damageSources().generic(), Float.MAX_VALUE);
            helper.assertTrue(player.isAlive() && space.getEntity(ESCAPE_FRAME) instanceof BodyHost wreck && wreck.role() == HostRole.WRECK, "the Drone did not get out");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEscapeOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, ESCAPE_PLAYER);
        BodyData body = Bodies.data(player);
        LinkState state = Links.state(player);
        helper.assertTrue(body.equals(droneMk3()) && state.docks().isEmpty(), "the player is not the Drone with nothing docked: " + state.docks());
        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 1 && player.getInventory().countItem(Items.GOLD_INGOT) == 0 && waiting(body, Items.GOLD_INGOT) == 0,
                "the Drone holds " + player.getInventory().countItem(Items.DIAMOND) + " diamonds and some gold");
        helper.assertTrue(state.known(ESCAPE_FRAME).filter(LinkState.KnownShell::wrecked).isPresent(), "the Mech's row does not say wreck: " + state.known(ESCAPE_FRAME));
        TestAreas.inEntityTickingArea(helper, ESCAPE_SPOT, 2, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(ESCAPE_FRAME) instanceof BodyHost frame && !frame.isRemoved()
                        && Links.state(player).known(ESCAPE_FRAME).filter(known -> known.epoch() == frame.epoch()).isPresent(), "the Mech is not back at its row's link number"))
                .thenExecuteAfter(60, () -> {
                    BodyHost wreck = (BodyHost) space.getEntity(ESCAPE_FRAME);
                    HostRole role = wreck.role();
                    int held = holds(wreck, Items.GOLD_INGOT);
                    wreck.discard();
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertTrue(role == HostRole.WRECK, "the Mech is back as a " + role + ", not the wreck it was made");
                    helper.assertTrue(held == 3, "the wreck holds " + held + " of 3 gold");
                    helper.succeed();
                }));
    }
}
