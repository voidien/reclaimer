package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.Climbs;
import com.voidreclaimer.link.Docks;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LeftDust;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A player climbs out of the main body into another of their own that stands parked ({@link Climbs}; the owner's answer, 2026-12-22): each
 * body keeps what is its own to the unit, dust with no room stays in the body left, every refusal comes before anything changes, both may
 * stand on a moving deck, and a crash on either side of the save leaves each thing once.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClimbGameTests {
    private ClimbGameTests() {}

    /** A parked shell of {@code player}'s that has stood a tick: not moving. */
    private static BodyHost shell(ServerPlayer player, Vec3 off, BodyData body) {
        BodyHost shell = BodyHost.spawn(player.serverLevel(), player.position().add(off), HostRole.SHELL, body, player.getUUID());
        shell.setOldPosAndRot();
        return shell;
    }

    private static ListTag carrying(ServerPlayer player, ItemStack stack, int slot) {
        CompoundTag tag = (CompoundTag) stack.save(player.registryAccess());
        tag.putByte("Slot", (byte) slot);
        ListTag items = new ListTag();
        items.add(tag);
        return items;
    }

    private static int holds(BodyHost host, Item item) {
        int count = 0;
        for (int i = 0; i < host.items().size(); i++) {
            ItemStack stack = ItemStack.parseOptional(host.registryAccess(), host.items().getCompound(i));
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    private static boolean close(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    private static float room(BodyData body, ServerPlayer player) {
        return Config.DUST_CAPACITY.get().floatValue() + Bodies.preview(body, player.registryAccess()).stats().dustCapacity();
    }

    /** The one shell of {@code player}'s round them, and a failure for none or two. */
    private static BodyHost onlyShell(GameTestHelper helper, ServerPlayer player) {
        List<BodyHost> all = player.serverLevel().getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(24.0), host -> !host.isRemoved());
        helper.assertTrue(all.size() == 1, all.size() + " bodies stand round the player, not 1");
        return all.get(0);
    }

    private static void tidy(ServerPlayer player) {
        player.serverLevel().getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(32.0)).forEach(BodyHost::discard);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
    }

    private static final BlockPos ROUND_TRIP = new BlockPos(1_668_000, 300, 0);

    /**
     * Out of an issued starter Drone into a named, painted Mech and back again. Each time every item, the charge, health, tether, effects,
     * parts with their issued marks, paint and name are in the body they belong to, one shell stands where the player stood, nothing is
     * linked, the hand's slot and the view stay, and the two events came with the right ids.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClimbOutAndBackKeepsEachBodysOwnToTheUnit(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, ROUND_TRIP, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, ROUND_TRIP.getX() + 0.5, ROUND_TRIP.getY(), ROUND_TRIP.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            IssuedParts.issueStarter(player);
            BodyData drone = Bodies.data(player);
            helper.assertTrue(drone.modules().values().stream().anyMatch(IssuedParts::issued), "the starter body has no issued part");
            player.setHealth(player.getMaxHealth() * 0.5f);
            float droneHealth = player.getHealth();
            EnergyData full = player.getData(ModAttachments.ENERGY);
            Energy.update(player, new EnergyData(full.capacity() * 0.5f, full.capacity(), false), true);
            EnergyData droneCharge = player.getData(ModAttachments.ENERGY);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            player.getInventory().selected = 3;
            TetherData droneTether = TetherData.NONE.withClip(GlobalPos.of(level.dimension(), ROUND_TRIP.offset(5, 0, 0)));
            player.setData(ModAttachments.TETHER, droneTether);
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2_400));
            player.setData(ModAttachments.DUST, DustData.of(120f, 0f, 3.5f, 0f));

            BodyData painted = Bodies.preset(BuiltinBodies.MECH, true);
            BodyData mechBody = painted.withCosmetics(painted.cosmetics().withAccent(0x123456));
            BodyHost mech = shell(player, new Vec3(2.0, 0.0, 0.0), mechBody);
            UUID mechId = mech.getUUID();
            mech.setHealth(mech.getMaxHealth() * 0.75f);
            float mechHealth = mech.getHealth();
            float mechStores = Bodies.view(mech).stats().energyCapacity();
            EnergyData mechCharge = new EnergyData(mechStores * 0.25f, mechStores, false);
            mech.setData(ModAttachments.ENERGY, mechCharge);
            mech.setItems(carrying(player, new ItemStack(Items.GOLD_INGOT, 3), 1));
            TetherData mechTether = TetherData.NONE.withClip(GlobalPos.of(level.dimension(), ROUND_TRIP.offset(-5, 0, 0))).withTeleportReadyAt(5_000L);
            mech.setData(ModAttachments.TETHER, mechTether);
            ListTag mechEffects = new ListTag();
            mechEffects.add(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2_400, 1).save());
            mech.setEffects(mechEffects);
            mech.setCustomName(Component.literal("Big Red"));
            Vec3 droneStood = player.position();
            Vec3 mechStood = mech.position();
            float yaw = player.getYRot();
            boolean mechTurnsSlowly = Double.isFinite(com.voidreclaimer.body.BodyTurning.degreesPerTick(Bodies.view(mech).stats()));

            // A second body, far off and below the Mech in the list: its number says whether the row a climb leaves is counted.
            player.setData(ModAttachments.LINK, Links.state(player).withKnown(new LinkState.KnownShell(UUID.randomUUID(), 0L,
                    Links.state(player).known(mechId).orElseThrow().at(), false, false)));
            List<Integer> numbers = new java.util.ArrayList<>(Signal.rows(player).stream().map(ShellRow::number).toList());
            Links.Result in = Climbs.climb(player, mech);
            helper.assertTrue(in == Links.Result.CLIMBED, "it did not climb in: " + in);
            numbers.addAll(Signal.rows(player).stream().map(ShellRow::number).toList());
            helper.assertTrue(mech.isRemoved(), "the Mech entered still stands in the world");
            BodyHost left = onlyShell(helper, player);
            UUID droneId = left.getUUID();
            LinkState state = Links.state(player);
            helper.assertTrue(!state.linked() && left.role() == HostRole.SHELL && player.getUUID().equals(left.owner()), "the climb linked, or the old body is no shell of the player's");
            helper.assertTrue(state.known(mechId).filter(LinkState.KnownShell::gone).isPresent()
                    && state.known(droneId).filter(known -> !known.gone() && known.epoch() == left.epoch()).isPresent(), "the list does not say one gone and one new: " + state.shells());
            helper.assertTrue(state.outbox(droneId).isPresent(), "no outbox holds the body left, so a crash now would lose it");
            helper.assertTrue(player.position().distanceTo(mechStood) < 0.01 && left.position().distanceTo(droneStood) < 0.01, "the bodies are not where they stood");
            helper.assertTrue(player.getInventory().selected == 3 && (mechTurnsSlowly || Math.abs(player.getYRot() - yaw) < 0.01f), "the hand's slot or the view jumped");
            helper.assertTrue(Bodies.data(player).equals(mechBody) && Bodies.data(left).equals(drone), "the parts, marks or paint are not each body's own");
            helper.assertTrue(Bodies.data(left).modules().values().stream().anyMatch(IssuedParts::issued), "the issued marks went");
            helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 3 && player.getInventory().countItem(Items.DIAMOND) == 0
                    && holds(left, Items.DIAMOND) == 7 && holds(left, Items.GOLD_INGOT) == 0, "the items are not each body's own");
            helper.assertTrue(close(player.getHealth(), mechHealth) && close(left.getHealth(), droneHealth), "health: " + player.getHealth() + " and " + left.getHealth());
            helper.assertTrue(player.getData(ModAttachments.ENERGY).equals(mechCharge) && left.getData(ModAttachments.ENERGY).equals(droneCharge),
                    "charge: " + player.getData(ModAttachments.ENERGY) + " and " + left.getData(ModAttachments.ENERGY));
            helper.assertTrue(player.getData(ModAttachments.TETHER).equals(mechTether) && left.getData(ModAttachments.TETHER).equals(droneTether),
                    "tethers: " + player.getData(ModAttachments.TETHER) + " and " + left.getData(ModAttachments.TETHER));
            helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED) && !player.hasEffect(MobEffects.NIGHT_VISION) && left.effects().size() == 1
                    && left.effects().getCompound(0).getString("id").equals("minecraft:night_vision"), "the effects are not each body's own: " + left.effects());
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(DustData.of(120f, 0f, 3.5f, 0f)) && LeftDust.in(left).amounts().isEmpty(), "the dust that fits did not come along");
            helper.assertTrue(!left.hasCustomName(), "the Mech's name is on the Drone");
            helper.assertTrue(TestEventListeners.CLIMB_EVENTS.getOrDefault(player.getUUID(), List.of())
                    .equals(List.of("climb " + mechId, "climbed " + mechId + " " + droneId)), "the events: " + TestEventListeners.CLIMB_EVENTS.get(player.getUUID()));

            left.setOldPosAndRot();
            Links.Result back = Climbs.climb(player, left);
            helper.assertTrue(back == Links.Result.CLIMBED, "it did not climb back: " + back);
            BodyHost again = onlyShell(helper, player);
            numbers.addAll(Signal.rows(player).stream().map(ShellRow::number).toList());
            helper.assertTrue(numbers.equals(List.of(1, 2, 1, 2, 1, 2)), "the two parked bodies' numbers before, after and back: " + numbers);
            helper.assertTrue(Bodies.data(player).equals(drone) && Bodies.data(again).equals(mechBody), "the bodies changed on the way back");
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 7 && holds(again, Items.GOLD_INGOT) == 3, "items were lost or made on the way back");
            helper.assertTrue(again.hasCustomName() && again.getCustomName().getString().equals("Big Red"), "the Mech lost its name while it was flown");
            helper.assertTrue(player.getData(ModAttachments.TETHER).equals(droneTether) && again.getData(ModAttachments.TETHER).equals(mechTether), "the tethers changed on the way back");
            helper.assertTrue(again.effects().size() == 1 && again.effects().getCompound(0).getString("id").equals("minecraft:speed")
                    && player.hasEffect(MobEffects.NIGHT_VISION), "the effects changed on the way back");
            helper.assertTrue(player.getData(ModAttachments.ENERGY).equals(droneCharge) && again.getData(ModAttachments.ENERGY).equals(mechCharge), "the charge changed on the way back");
            tidy(player);
            helper.succeed();
        });
    }

    private static final BlockPos REFUSALS = new BlockPos(1_668_500, 300, 0);

    private static void refused(GameTestHelper helper, ServerPlayer player, BodyHost shell, Links.Result why, String what) {
        LinkState list = Links.state(player);
        BodyData body = Bodies.data(player);
        Links.Result result = Climbs.climb(player, shell);
        helper.assertTrue(result == why, what + ": " + result + ", not " + why);
        helper.assertTrue(Links.state(player).equals(list) && Bodies.data(player).equals(body) && player.getInventory().countItem(Items.DIAMOND) == 7,
                what + ": refused, but something changed");
    }

    /** What the player is told of a refusal by a number: the reason, what was measured and the most allowed, on the action bar. */
    private static void assertSaid(GameTestHelper helper, ServerPlayer player, BodyHost shell, Links.Result result, String key, String measured, String most) {
        var sent = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
        Climbs.say(player, result, shell);
        TestPlayers.stopRecording(player);
        helper.assertTrue(sent.size() == 1 && sent.get(0) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket said && said.overlay()
                && said.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words && words.getKey().equals(key)
                && measured.equals(words.getArgs()[1]) && most.equals(words.getArgs()[2]), "the refusal said " + sent);
    }

    /** Each rule that refuses a climb, one at a time, with nothing changed; an addon's no; and the climb once every rule holds. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClimbIsRefusedUnlessEveryRuleHolds(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, REFUSALS, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, REFUSALS.getX() + 0.5, REFUSALS.getY(), REFUSALS.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE, true));
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            Vec3 near = new Vec3(2.0, 0.0, 0.0);

            BodyHost others = BodyHost.spawn(level, player.position().add(near), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), UUID.randomUUID());
            others.setOldPosAndRot();
            refused(helper, player, others, Links.Result.NOT_YOURS, "someone else's Mech");
            others.discard();

            BodyHost mech = shell(player, near, Bodies.preset(BuiltinBodies.MECH));
            LinkState listed = Links.state(player);
            LinkState.KnownShell row = listed.known(mech.getUUID()).orElseThrow();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            refused(helper, player, mech, Links.Result.NOT_A_SHELL, "a shell off the list");
            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(row.shell(), row.epoch() + 1, row.at(), false, false)));
            refused(helper, player, mech, Links.Result.NOT_A_SHELL, "an old copy of a shell");
            player.setData(ModAttachments.LINK, listed);

            BodyData whole = Bodies.data(mech);
            mech.wear(whole.withDocked(Bodies.preset(BuiltinBodies.DRONE)));
            refused(helper, player, mech, Links.Result.BODY_DOCKED, "a Mech with a Drone docked in it");
            mech.wear(whole);
            BodyData own = Bodies.data(player);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH).withDocked(Bodies.preset(BuiltinBodies.DRONE)));
            refused(helper, player, mech, Links.Result.BODY_DOCKED, "out of a Mech with a Drone docked in it");
            Bodies.store(player, own);

            var cart = EntityType.MINECART.create(level);
            cart.setPos(player.position());
            level.addFreshEntity(cart);
            helper.assertTrue(player.startRiding(cart, true), "the player could not sit down");
            refused(helper, player, mech, Links.Result.RIDING, "from a seat");
            player.stopRiding();
            cart.discard();

            Vec3 stood = mech.position();
            mech.setPos(player.getBoundingBox().maxX + 2.5 + mech.getBbWidth() / 2.0, mech.getY(), mech.getZ());
            mech.setOldPosAndRot();
            refused(helper, player, mech, Links.Result.BODY_TOO_FAR, "from two and a half blocks off, box to box");
            assertSaid(helper, player, mech, Links.Result.BODY_TOO_FAR, "message.void_reclaimer.separate.dock_refused_far", "2.5", "2.0");
            mech.setPos(stood);
            mech.setOldPosAndRot();
            mech.xo = mech.getX() - 0.075;
            refused(helper, player, mech, Links.Result.BODY_MOVING, "a Mech going a block and a half a second");
            assertSaid(helper, player, mech, Links.Result.BODY_MOVING, "message.void_reclaimer.separate.dock_refused_speed", "1.5", "1.0");
            mech.setOldPosAndRot();

            helper.assertTrue(TestEventListeners.CLIMB_EVENTS.get(player.getUUID()) == null, "an addon was asked about a climb the rules refuse");
            player.addTag(TestEventListeners.REFUSE_CLIMB);
            refused(helper, player, mech, Links.Result.CANCELLED, "an addon's no");
            player.removeTag(TestEventListeners.REFUSE_CLIMB);

            helper.assertTrue(Links.link(player, mech) == Links.Result.LINKED, "it did not link");
            BodyHost second = shell(player, near.scale(-1.0), Bodies.preset(BuiltinBodies.MECH));
            Links.Result linked = Climbs.climb(player, second);
            helper.assertTrue(linked == Links.Result.ALREADY_LINKED, "while linked: " + linked);
            second.discard();
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
            mech = (BodyHost) level.getEntity(mech.getUUID());
            mech.setOldPosAndRot();
            BodyHost entered = mech;
            Links.Result result = Climbs.climb(player, entered);
            helper.assertTrue(result == Links.Result.CLIMBED, "it did not climb once every rule held: " + result);
            Links.Result twice = Climbs.climb(player, entered);
            helper.assertTrue(twice == Links.Result.NOT_A_SHELL, "climbed into a body already entered: " + twice);
            tidy(player);
            helper.succeed();
        });
    }

    private static final BlockPos DUST = new BlockPos(1_669_000, 300, 0);

    /**
     * Out of a full Mech with more dust than a Drone stores: the reserve comes along up to the Drone's room, and the rest waits in the Mech,
     * through a link into it and back, a climb back in, and a scrap, whose wreck hands it out as there is room and only then goes. At
     * each step no kind is over the room there is, and the two together are what there was.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dustWithNoRoomWaitsInTheBodyLeftAndComesBack(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, DUST, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, DUST.getX() + 0.5, DUST.getY(), DUST.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BodyData mechBody = Bodies.preset(BuiltinBodies.MECH, true);
            BodyData droneBody = Bodies.preset(BuiltinBodies.DRONE);
            float big = room(mechBody, player);
            float small = room(droneBody, player);
            helper.assertTrue(big > small + 50f, "the Mech stores no more than the Drone, so this proves nothing: " + big + " and " + small);
            Bodies.store(player, mechBody);
            DustData all = DustData.of(big, small, 12.5f, 0f);
            player.setData(ModAttachments.DUST, all);
            BodyHost drone = shell(player, new Vec3(2.0, 0.0, 0.0), droneBody);
            helper.assertTrue(Climbs.climb(player, drone) == Links.Result.CLIMBED, "it did not climb into the Drone");
            BodyHost mech = onlyShell(helper, player);
            UUID mechId = mech.getUUID();
            DustData kept = DustData.of(small, small, 12.5f, 0f);
            DustData waits = DustData.of(big - small, 0f, 0f, 0f);
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(kept) && LeftDust.in(mech).equals(waits),
                    "the reserve is " + player.getData(ModAttachments.DUST) + " and the Mech holds " + LeftDust.in(mech));
            helper.assertTrue(DustData.capacity(player) == small, "the Drone's room is " + DustData.capacity(player));

            // A link flies the body, not the mind's store: the dust stays the Mech's all the way.
            mech.setOldPosAndRot();
            helper.assertTrue(Links.link(player, mech) == Links.Result.LINKED, "it did not link into the Mech");
            helper.assertTrue(LeftDust.in(player).equals(waits), "the Mech flown by a link lost its dust: " + LeftDust.in(player));
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
            mech = (BodyHost) level.getEntity(mechId);
            helper.assertTrue(mech != null && LeftDust.in(mech).equals(waits) && LeftDust.in(player).amounts().isEmpty(), "the dust did not stay the Mech's through a link");
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(kept), "a link changed the reserve");

            mech.setOldPosAndRot();
            helper.assertTrue(Climbs.climb(player, mech) == Links.Result.CLIMBED, "it did not climb back into the Mech");
            BodyHost droneLeft = onlyShell(helper, player);
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(all) && LeftDust.in(droneLeft).amounts().isEmpty() && LeftDust.in(player).amounts().isEmpty(),
                    "climbed back in, the reserve is " + player.getData(ModAttachments.DUST));

            droneLeft.setOldPosAndRot();
            helper.assertTrue(Climbs.climb(player, droneLeft) == Links.Result.CLIMBED, "it did not climb out again");
            BodyHost wreck = onlyShell(helper, player);
            player.setShiftKeyDown(true);
            wreck.interact(player, InteractionHand.MAIN_HAND);
            wreck.interact(player, InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
            helper.assertTrue(wreck.role() == HostRole.WRECK && LeftDust.in(wreck).equals(waits), "the scrapped Mech lost its dust: " + LeftDust.in(wreck));
            // Everything but the dust is out: the wreck stays, for the dust there is no room for.
            wreck.setItems(new ListTag());
            player.setData(ModAttachments.DUST, kept.with(DustKinds.METALLIC, small - 40f));
            wreck.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(!wreck.isRemoved() && close(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC), small)
                    && close(LeftDust.in(wreck).get(DustKinds.METALLIC), big - small - 40f), "salvage with room for 40: the wreck gone " + wreck.isRemoved()
                    + ", the reserve " + player.getData(ModAttachments.DUST) + ", waiting " + LeftDust.in(wreck));
            Bodies.store(player, mechBody);
            wreck.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(wreck.isRemoved() && close(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC), big - 40f),
                    "salvage with room for all: the wreck gone " + wreck.isRemoved() + ", the reserve " + player.getData(ModAttachments.DUST));
            tidy(player);
            helper.succeed();
        });
    }

    private static final BlockPos DOCKED_DUST = new BlockPos(1_669_500, 300, 0);

    /** A frame with dust left in it, docked into: what there is room for goes to the reserve at once, and the rest as room opens, never lost. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dustLeftInAFrameJoinsTheReserveAtADock(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, DOCKED_DUST, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, DOCKED_DUST.getX() + 0.5, DOCKED_DUST.getY(), DOCKED_DUST.getZ() + 0.5);
            BodyData drone = Bodies.preset(BuiltinBodies.DRONE, true);
            BodyData.Mount core = drone.modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.CORE).findFirst().orElseThrow();
            Bodies.store(player, drone.withModule(core, new ItemStack(ModItems.CORE_MK3.get())));
            BodyHost mech = shell(player, new Vec3(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            float room = Config.DUST_CAPACITY.get().floatValue() + Docks.whole(player, mech).stats().dustCapacity();
            player.setData(ModAttachments.DUST, DustData.of(room - 30f, 0f, 0f, 0f));
            LeftDust.set(mech, DustData.of(100f, 5f, 0f, 0f));
            helper.assertTrue(Docks.dock(player, mech) == Links.Result.DOCKED, "it did not dock");
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(DustData.of(room, 5f, 0f, 0f)) && LeftDust.in(player).equals(DustData.of(70f, 0f, 0f, 0f)),
                    "docked, the reserve is " + player.getData(ModAttachments.DUST) + " and " + LeftDust.in(player) + " waits");
            player.setData(ModAttachments.DUST, DustData.of(room - 70f, 5f, 0f, 0f));
            for (int tick = 0; tick < 21; tick++) {
                player.doTick();
                player.tickCount++;
            }
            float reserve = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
            helper.assertTrue(close(reserve, room) && LeftDust.in(player).amounts().isEmpty(), "with room again the reserve is " + reserve + " of " + room + " and "
                    + LeftDust.in(player) + " waits");
            tidy(player);
            helper.succeed();
        });
    }

    /** A saved body from before dust and a name were kept in it reads with neither, and one with none saves as it did then. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aSavedBodyFromBeforeLeftDustLoads(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        BodySnapshot plain = new BodySnapshot(Bodies.preset(BuiltinBodies.MECH), new EnergyData(50f, 100f, false), TetherData.NONE, new ListTag(), 0, 20f, new ListTag());
        CompoundTag saved = plain.save(access);
        helper.assertTrue(!saved.contains("left_dust") && !saved.contains("name"), "a body with no dust left in it saves as something new: " + saved.getAllKeys());
        BodySnapshot read = BodySnapshot.load(saved, access).orElse(null);
        helper.assertTrue(read != null && read.leftDust().amounts().isEmpty() && read.name().isEmpty(), "an old save did not read with none of either: " + read);
        BodySnapshot holding = plain.withLeftDust(DustData.of(12.5f, 0f, 0f, 0f));
        BodySnapshot again = BodySnapshot.load(holding.save(access), access).orElse(null);
        helper.assertTrue(again != null && again.leftDust().equals(holding.leftDust()), "the dust left did not come through a save: " + again);
        CompoundTag named = new BodySnapshot(plain.body(), plain.energy(), plain.tether(), plain.items(), 0, 20f, plain.effects(), DustData.EMPTY,
                java.util.Optional.of(Component.literal("Big Red"))).save(access);
        helper.assertTrue(named.contains("name"), "a body's name is saved under another key than \"name\", which old saves have: " + named.getAllKeys());
        BodySnapshot readName = BodySnapshot.load(named, access).orElse(null);
        helper.assertTrue(readName != null && readName.name().filter(Component.literal("Big Red")::equals).isPresent(), "the name did not come through a save: " + readName);
        helper.succeed();
    }

    private static final BlockPos DECK = new BlockPos(1_670_000, 230, 8);
    private static final Vec3 DRIFT = new Vec3(6.0, 0.0, 0.0);
    private static final int WATCHED = 40;

    /** Both bodies stand held on a deck that drifts: after the climb each stands, held, where the other stood, and rides it on without sliding. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClimbOnAMovingDeckLeavesBothStandingOnIt(GameTestHelper helper) {
        climbOnADeck(helper, DECK, false);
    }

    private static final BlockPos FLOWN_DECK = new BlockPos(1_696_000, 230, 8);

    /**
     * The same climb by a Drone that flies over the deck, its thrusters on, so that no hold has it: the Drone left is held where it flew, by
     * the deck's field, and rides the deck on, not left at rest in space behind the ship.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClimbByAFlyerOverAMovingDeckLeavesItsBodyRidingIt(GameTestHelper helper) {
        climbOnADeck(helper, FLOWN_DECK, true);
    }

    /** Where a flyer flies on the deck, before its climb: a little over it. */
    private static final Vec3 FLOWN = new Vec3(-0.5, 0.8, -0.5);

    /** Keeps a flyer over the deck at {@code local}, as one keeping pace with the ship is, and runs its tick. */
    private static void keepsPace(ServerLevel space, ServerPlayer player, HeldDecks.Deck deck, Vec3 local) {
        Vec3 at = deck.world(deck.local(local.x, local.y, local.z));
        player.setPos(at.x, at.y, at.z);
        player.setDeltaMovement(com.voidreclaimer.body.ShipMotion.speedAt(space, deck.ship(), at));
        Holds.decide(player);
        player.doTick();
        player.setPos(at.x, at.y, at.z);
    }

    private static void climbOnADeck(GameTestHelper helper, BlockPos spot, boolean flies) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, spot, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, spot.getX() + 0.5, spot.getY() + 20, spot.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            // Thrusters off, as one standing on a deck has them: on, the rule lets the body go to fly.
            if (!flies) {
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player,
                        new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS));
            }
            ShellTakeoverOnDeckGameTests.Rig rig = new ShellTakeoverOnDeckGameTests.Rig();
            Runnable each = () -> {
                var generator = HeldDecks.generatorAboard(space, rig.deck);
                if (generator != null) {
                    generator.energy().receiveEnergy(generator.energyCapacity(), false);
                }
                Holds.decide(player);
                player.doTick();
                Holds.travel(player);
            };
            Links.Result[] result = {null};
            Vec3[] stood = {null, null, null};
            BodyHost[] left = {null};
            double[] worst = {0.0, 0.0};
            int[] off = {0, 0};
            String[] before = {""};
            ShellTakeoverOnDeckGameTests.rig(space, player, spot.offset(-8, 0, 0), DRIFT, rig, helper.startSequence())
                    .thenExecute(() -> {
                        if (flies) {
                            return;
                        }
                        Vec3 at = rig.deck.world(rig.deck.local(-0.5, 0.0, -0.5));
                        player.teleportTo(at.x, at.y, at.z);
                        player.setDeltaMovement(com.voidreclaimer.body.ShipMotion.speedAt(space, rig.deck.ship(), at));
                        Holds.standOn(player, rig.deck.ship(), Direction.UP);
                    })
                    .thenExecuteFor(10, () -> {
                        if (flies) {
                            keepsPace(space, player, rig.deck, FLOWN);
                        } else {
                            each.run();
                        }
                    })
                    .thenExecute(() -> {
                        Hold own = Holds.of(player);
                        Hold its = Holds.of(rig.shell);
                        before[0] = "held before: the player " + (own != null) + ", the shell " + (its != null) + "; the gate " + Climbs.gate(player, rig.shell);
                        stood[0] = flies ? own == null ? rig.deck.ship().logicalPose().transformPositionInverse(player.position()) : null
                                : own == null ? null : own.feet;
                        stood[1] = its == null ? null : its.feet;
                        var now = rig.deck.ship().logicalPose().position();
                        stood[2] = new Vec3(now.x(), now.y(), now.z());
                        result[0] = Climbs.climb(player, rig.shell);
                        left[0] = space.getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(12.0), host -> host != rig.shell && !host.isRemoved())
                                .stream().findFirst().orElse(null);
                    })
                    .thenExecuteFor(WATCHED, () -> {
                        if (result[0] != Links.Result.CLIMBED || left[0] == null || stood[0] == null || stood[1] == null) {
                            return;
                        }
                        each.run();
                        for (int body = 0; body < 2; body++) {
                            Hold hold = Holds.of(body == 0 ? player : left[0]);
                            if (hold == null || !hold.ship.equals(rig.deck.ship().getUniqueId())) {
                                off[body]++;
                            } else {
                                // A body left where it flew falls onto the deck under it.
                                Vec3 strayed = hold.feet.subtract(stood[1 - body]);
                                worst[body] = Math.max(worst[body], flies && body == 1 ? strayed.horizontalDistance() : strayed.length());
                            }
                        }
                    })
                    .thenExecute(() -> {
                        var now = rig.deck.ship().logicalPose().position();
                        double went = stood[2].distanceTo(new Vec3(now.x(), now.y(), now.z()));
                        String facts = String.format(java.util.Locale.ROOT, "%s; climbed %s, the body left %s; in %d ticks the deck went %.2f blocks, the player was off "
                                + "it in %d and strayed %.3f, the body left was off it in %d and strayed %.3f", before[0], result[0], left[0] != null, WATCHED, went,
                                off[0], worst[0], off[1], worst[1]);
                        Holds.release(player);
                        for (BodyHost host : space.getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(24.0))) {
                            host.discard();
                        }
                        rig.deck.remove(space);
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.assertTrue(stood[0] != null && stood[1] != null && result[0] == Links.Result.CLIMBED && left[0] != null, "no climb on the moving deck: " + facts);
                        helper.assertTrue(went > 3.0, "the deck did not move, so this proves nothing: " + facts);
                        helper.assertTrue(off[0] == 0 && off[1] == 0 && worst[0] < 0.1 && worst[1] < (flies ? 0.3 : 0.1), "the two do not stand where the other stood on the deck: " + facts);
                    })
                    .thenSucceed();
        });
    }

    private static final BlockPos NO_FIELD_DECK = new BlockPos(1_697_000, 230, 8);
    private static final BlockPos STILL_DECK = new BlockPos(1_698_000, 230, 8);

    /**
     * Out of a Drone that flies over a parked Mech, above where the deck's field ends: nothing would hold the Drone there, so on a deck that
     * moves the climb is refused with nothing changed and the player told why.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClimbThatWouldLeaveABodyBehindAMovingShipIsRefused(GameTestHelper helper) {
        climbOverTheField(helper, NO_FIELD_DECK, DRIFT, Links.Result.WOULD_DRIFT_OFF);
    }

    /** The same over a deck at rest: the Drone stays beside it, so the climb goes through. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClimbOutOfAFieldsReachOverAStillDeckGoesThrough(GameTestHelper helper) {
        climbOverTheField(helper, STILL_DECK, Vec3.ZERO, Links.Result.CLIMBED);
    }

    private static void climbOverTheField(GameTestHelper helper, BlockPos spot, Vec3 drift, Links.Result expected) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, spot, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, spot.getX() + 0.5, spot.getY() + 20, spot.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            ShellTakeoverOnDeckGameTests.Rig rig = new ShellTakeoverOnDeckGameTests.Rig();
            ShellTakeoverOnDeckGameTests.rig(space, player, drift.lengthSqr() > 0.0 ? spot.offset(-8, 0, 0) : spot, drift, rig, helper.startSequence())
                    .thenExecute(() -> HeldDecks.generatorAboard(space, rig.deck).setRadius(3))
                    .thenExecuteFor(10, () -> {
                        var generator = HeldDecks.generatorAboard(space, rig.deck);
                        generator.energy().receiveEnergy(generator.energyCapacity(), false);
                        keepsPace(space, player, rig.deck, new Vec3(1.0, rig.shell.getBbHeight() + 1.5, 1.0));
                    })
                    .thenExecute(() -> {
                        LinkState list = Links.state(player);
                        BodyData body = Bodies.data(player);
                        String facts = "the Mech held " + Holds.isHeld(rig.shell) + ", the player held " + Holds.isHeld(player) + ", the frame for its body "
                                + Holds.frameIfLeft(player) + ", the gate " + Climbs.gate(player, rig.shell);
                        boolean apart = Holds.isHeld(rig.shell) && !Holds.isHeld(player);
                        var sent = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                        Links.Result result = Climbs.climb(player, rig.shell);
                        Climbs.say(player, result, rig.shell);
                        TestPlayers.stopRecording(player);
                        boolean kept = Links.state(player).equals(list) && Bodies.data(player).equals(body) && player.getInventory().countItem(Items.DIAMOND) == 7;
                        boolean said = sent.stream().anyMatch(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line
                                && line.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                                && java.util.Arrays.asList(words.getArgs()).contains(Links.Result.WOULD_DRIFT_OFF.text()));
                        Holds.release(player);
                        for (BodyHost host : space.getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(24.0))) {
                            host.discard();
                        }
                        rig.deck.remove(space);
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.assertTrue(apart, "not a flyer over a held Mech: " + facts);
                        helper.assertTrue(result == expected, "the climb ended " + result + ", not " + expected + ": " + facts);
                        boolean refused = expected != Links.Result.CLIMBED;
                        helper.assertTrue(kept == refused && said == refused, "refused " + refused + ", but kept as it was " + kept + " and told why " + said);
                    })
                    .thenSucceed();
        });
    }

    private static final BlockPos LINK_COMING = new BlockPos(1_699_000, 300, 0);

    /** A link asked for from this body and still looking for its far shell: no climb until it has ended, or it would start from the other body. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClimbWaitsForALinkOnItsWay(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, LINK_COMING, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, LINK_COMING.getX() + 0.5, LINK_COMING.getY(), LINK_COMING.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            BodyHost mech = shell(player, new Vec3(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            UUID gone = new UUID(LINK_COMING.getX(), 1L);
            Vec3 far = new Vec3(LINK_COMING.getX() + 200.5, 300, 200.5);
            com.voidreclaimer.gametest.WaitSpots.waitsOn(helper, player.serverLevel(), far, "far shell");
            player.setData(ModAttachments.LINK, Links.state(player).withKnown(new LinkState.KnownShell(gone, 1L,
                    new LinkState.Place(player.level().dimension(), far, 0f, 0f), false, false)));
            List<Links.Result> heard = new java.util.ArrayList<>();
            Links.requestLink(player, gone, heard::add);
            refused(helper, player, mech, Links.Result.WAITING, "with a link on its way");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(heard.isEmpty(), "nothing came of the link"))
                    .thenExecute(() -> {
                        mech.setOldPosAndRot();
                        // One found and to be made at the end of this tick is on its way too.
                        Links.requestLink(player, mech, heard::add);
                        refused(helper, player, mech, Links.Result.WAITING, "with a link to be made this tick");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(heard.size() == 2, "nothing came of the second link"))
                    .thenExecute(() -> {
                        helper.assertTrue(heard.get(1) == Links.Result.LINKED && Links.wake(player) == Links.Result.WOKEN, "the second link: " + heard);
                        BodyHost parked = (BodyHost) player.serverLevel().getEntity(mech.getUUID());
                        parked.setOldPosAndRot();
                        Links.Result result = Climbs.climb(player, parked);
                        helper.assertTrue(result == Links.Result.CLIMBED, "once the links had ended it did not climb: " + result);
                        tidy(player);
                    })
                    .thenSucceed();
        });
    }

    private static final BlockPos REISSUED = new BlockPos(1_699_000, 300, 3_000);

    /**
     * A starter Drone climbed out of, a death in the body worn since (a new starter body, the next issue), and a climb back into the first
     * Drone: a part taken off it goes back on, and one it carried from before the death still fits nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anIssuedDroneClimbedBackIntoAfterADeathTakesItsOwnParts(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, REISSUED, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, REISSUED.getX() + 0.5, REISSUED.getY(), REISSUED.getZ() + 0.5);
            IssuedParts.issueStarter(player);
            int first = IssuedParts.current(player);
            player.getInventory().setItem(4, IssuedParts.issue(new ItemStack(ModItems.CORE_MK3.get()), first));
            BodyHost mech = shell(player, new Vec3(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(Climbs.climb(player, mech) == Links.Result.CLIMBED, "it did not climb into the Mech");
            BodyHost drone = onlyShell(helper, player);
            IssuedParts.issueStarter(player);
            drone.setOldPosAndRot();
            helper.assertTrue(Climbs.climb(player, drone) == Links.Result.CLIMBED, "it did not climb back into the Drone");
            BodyData body = Bodies.data(player);
            List<ItemStack> fitted = new java.util.ArrayList<>(body.modules().values());
            fitted.addAll(body.sections().values());
            fitted.removeIf(stack -> !IssuedParts.issued(stack));
            helper.assertTrue(!fitted.isEmpty() && fitted.stream().allMatch(stack -> IssuedParts.fits(player, stack)), "a part of the Drone's own fits it no more: " + fitted);
            ItemStack stashed = player.getInventory().getItem(4);
            helper.assertTrue(stashed.is(ModItems.CORE_MK3.get()) && !IssuedParts.fits(player, stashed), "a part stashed before the death fits after it: " + stashed);
            tidy(player);
            helper.succeed();
        });
    }

    private static final BlockPos DEPLOYER = new BlockPos(1_699_000, 300, 6_000);

    /** A wreck used by a machine's fake player, as Create's Deployer does: it takes the items, and the dust waits in the wreck for a player. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMachineSalvagingAWreckLeavesItsDust(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, DEPLOYER, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, DEPLOYER.getX() + 0.5, DEPLOYER.getY(), DEPLOYER.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            player.setData(ModAttachments.DUST, DustData.EMPTY);
            BodyHost wreck = shell(player, new Vec3(2.0, 0.0, 0.0), Bodies.preset(BuiltinBodies.MECH));
            wreck.setRole(HostRole.WRECK);
            wreck.setItems(carrying(player, new ItemStack(Items.GOLD_INGOT, 3), 0));
            DustData waits = DustData.of(40f, 5f, 0f, 0f);
            LeftDust.set(wreck, waits);
            var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.get(player.serverLevel(),
                    new com.mojang.authlib.GameProfile(new UUID(0x7E57L, 0xDE91L), "vr_deployer"));
            fake.setData(ModAttachments.DUST, DustData.EMPTY);
            wreck.interact(fake, InteractionHand.MAIN_HAND);
            wreck.interact(fake, InteractionHand.MAIN_HAND);
            int gold = fake.getInventory().countItem(Items.GOLD_INGOT);
            fake.getInventory().clearContent();
            helper.assertTrue(gold == 3 && !wreck.isRemoved() && LeftDust.in(wreck).equals(waits) && fake.getData(ModAttachments.DUST).total() == 0f,
                    "the machine took " + gold + " gold and " + fake.getData(ModAttachments.DUST) + ", the wreck is gone " + wreck.isRemoved() + " and holds " + LeftDust.in(wreck));
            wreck.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(wreck.isRemoved() && player.getData(ModAttachments.DUST).equals(waits), "the player's salvage left the dust: " + player.getData(ModAttachments.DUST));
            tidy(player);
            helper.succeed();
        });
    }

    private static final UUID AFTER_PLAYER = new UUID(0x7E57L, 0xC11BL);
    private static final UUID AFTER_SHELL = new UUID(0x7E57L, 0xC11CL);
    private static final BlockPos AFTER_SPOT = new BlockPos(1_668_000, 300, 2_000);
    private static final UUID EARLY_PLAYER = new UUID(0x7E57L, 0xC11DL);
    private static final UUID EARLY_SHELL = new UUID(0x7E57L, 0xC11EL);
    private static final BlockPos EARLY_SPOT = new BlockPos(1_669_000, 300, 2_000);

    /** A Mech with 7 diamonds and more dust than a Drone stores, a parked Drone with 5 emeralds beside it, all of it on disk. Then {@code then}. */
    private static void savedPair(GameTestHelper helper, BlockPos spot, UUID account, UUID shellId, java.util.function.BiConsumer<ServerPlayer, BodyHost> then) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, spot, 2, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, account);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.hasChangedDimension();
            player.getInventory().clearContent();
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
            player.setData(ModAttachments.DUST, DustData.of(room(Bodies.data(player), player), 0f, 0f, 0f));
            BodyHost drone = BodyHost.spawnWithId(space, player.position().add(2.0, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID(), shellId);
            drone.setItems(carrying(player, new ItemStack(Items.EMERALD, 5), 0));
            drone.setOldPosAndRot();
            player.server.saveEverything(true, true, true);
            then.accept(player, drone);
        });
    }

    /** After a crash: one body stands there, and items and dust are each in the world once, in the body {@code climbed} or not says. */
    private static void eachOnce(GameTestHelper helper, BlockPos spot, UUID account, UUID shellId, boolean climbed) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, account);
        float big = room(Bodies.preset(BuiltinBodies.MECH, true), player);
        float small = room(Bodies.preset(BuiltinBodies.DRONE), player);
        AABB round = new AABB(spot).inflate(24.0);
        TestAreas.inEntityTickingArea(helper, spot, 2, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!space.getEntitiesOfClass(BodyHost.class, round).isEmpty(), "no body came back"))
                .thenExecuteAfter(60, () -> {
                    List<BodyHost> hosts = space.getEntitiesOfClass(BodyHost.class, round, host -> !host.isRemoved());
                    boolean one = hosts.size() == 1;
                    BodyHost host = hosts.get(0);
                    String facts = hosts.size() + " bodies stand there, " + host.getUUID() + " with " + holds(host, Items.DIAMOND) + " diamonds, " + holds(host, Items.EMERALD)
                            + " emeralds and " + LeftDust.in(host) + "; the player has " + player.getInventory().countItem(Items.DIAMOND) + " diamonds, "
                            + player.getInventory().countItem(Items.EMERALD) + " emeralds and " + player.getData(ModAttachments.DUST);
                    boolean bodies = Bodies.chassisKey(Bodies.data(player)).filter((climbed ? BuiltinBodies.DRONE : BuiltinBodies.MECH)::equals).isPresent()
                            && Bodies.chassisKey(Bodies.data(host)).filter((climbed ? BuiltinBodies.MECH : BuiltinBodies.DRONE)::equals).isPresent();
                    boolean items = climbed
                            ? holds(host, Items.DIAMOND) == 7 && holds(host, Items.EMERALD) == 0 && player.getInventory().countItem(Items.EMERALD) == 5
                                    && player.getInventory().countItem(Items.DIAMOND) == 0
                            : holds(host, Items.EMERALD) == 5 && holds(host, Items.DIAMOND) == 0 && player.getInventory().countItem(Items.DIAMOND) == 7
                                    && player.getInventory().countItem(Items.EMERALD) == 0;
                    boolean dust = close(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC), climbed ? small : big)
                            && close(LeftDust.in(host).get(DustKinds.METALLIC), climbed ? big - small : 0f);
                    boolean id = host.getUUID().equals(shellId) != climbed;
                    hosts.forEach(BodyHost::discard);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertTrue(one && id, "not the one body there should be: " + facts);
                    helper.assertTrue(bodies, "the bodies are not each where they should be: " + facts);
                    helper.assertTrue(items, "an item is lost, doubled or in the other body: " + facts);
                    helper.assertTrue(dust, "the dust is lost, doubled or in the other body: " + facts);
                    helper.succeed();
                }));
    }

    /** Killed right after the climb's save, with no chunk saved: the body left comes back from the outbox and the entered one's old copy goes. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aClimbOutlivesACrashBeforeRestart(GameTestHelper helper) {
        savedPair(helper, AFTER_SPOT, AFTER_PLAYER, AFTER_SHELL, (player, drone) -> {
            Links.Result result = Climbs.climb(player, drone);
            helper.assertTrue(result == Links.Result.CLIMBED, "it did not climb: " + result);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aClimbOutlivesACrashAfterRestart(GameTestHelper helper) {
        eachOnce(helper, AFTER_SPOT, AFTER_PLAYER, AFTER_SHELL, true);
    }

    /** Killed in the middle of the climb, as the body entered leaves the world and before the player file is written: nothing has happened. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aClimbCutOffBeforeItsSaveNeverHappenedBeforeRestart(GameTestHelper helper) {
        savedPair(helper, EARLY_SPOT, EARLY_PLAYER, EARLY_SHELL, (player, drone) -> {
            TestEventListeners.AS_IT_LEAVES.put(EARLY_SHELL, RestartTests::crash);
            Links.Result result = Climbs.climb(player, drone);
            helper.fail("the climb ended (" + result + ") and the crash never came");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aClimbCutOffBeforeItsSaveNeverHappenedAfterRestart(GameTestHelper helper) {
        eachOnce(helper, EARLY_SPOT, EARLY_PLAYER, EARLY_SHELL, false);
    }
}
