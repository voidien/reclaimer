package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodySplit;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Titan comes apart into a saucer and a drive half, each a body in its own right, and goes back together. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TitanSplitGameTests {
    private TitanSplitGameTests() {}

    @GameTest(template = "empty")
    public static void aTitanSplitsIntoTwoWorkingBodiesAndJoinsAgain(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        Chassis drive = BuiltinBodies.CHASSIS.get(BuiltinBodies.TITAN_DRIVE);
        BodyData whole = Bodies.preset(BuiltinBodies.TITAN);
        helper.assertTrue(BodySplit.canSplit(whole, drive), "a whole Titan can't split");
        BodySplit.Parts parts = BodySplit.split(whole, drive);
        var saucer = Bodies.preview(parts.rest(), access);
        var half = Bodies.preview(parts.half(), access);
        helper.assertTrue(saucer.chassis().equals(BuiltinBodies.CHASSIS.get(BuiltinBodies.TITAN)), "the saucer is not a Titan any more");
        helper.assertTrue(half.chassis().equals(drive), "the drive half is a " + half.chassis().coreSocket());
        helper.assertTrue(BodyRules.normalize(parts.rest(), saucer.chassis()).returned().isEmpty(), "the saucer lost parts");
        helper.assertTrue(BodyRules.normalize(parts.half(), half.chassis()).returned().isEmpty(), "the drive half lost parts");
        helper.assertTrue(saucer.stats().flight().maxSpeed() > 0.0 && saucer.stats().flight().acceleration() > 0.0, "the saucer can't fly");
        helper.assertTrue(half.stats().flight().maxSpeed() > 0.0 && half.stats().flight().acceleration() > 0.0, "the drive half can't fly");
        helper.assertTrue(half.stats().mass() < Bodies.preview(whole, access).stats().mass(), "the half is as heavy as the whole");
        // The neck's own core goes with it, so the half holds a charge of its own (the owner's answer, 2026-11-12).
        helper.assertTrue(parts.half().module(new BodyData.Mount("neck", com.voidreclaimer.api.body.ModuleKind.CORE, 0)).is(com.voidreclaimer.registry.ModItems.CORE_MK4.get()),
                "the drive half has no core: " + parts.half().modules().keySet());
        helper.assertTrue(half.stats().coreTier() == 4 && Math.abs(half.stats().energyCapacity() - saucer.stats().energyCapacity()) < 0.01f,
                "the drive half holds " + half.stats().energyCapacity() + " at tier " + half.stats().coreTier() + ", the saucer " + saucer.stats().energyCapacity());
        helper.assertTrue(!saucer.stats().overloaded(), "the saucer is overloaded: " + saucer.stats().mass() + " on " + saucer.stats().massBudget());
        helper.assertTrue(!half.stats().overloaded(), "the drive half is overloaded: " + half.stats().mass() + " on " + half.stats().massBudget());
        helper.assertTrue(half.stats().flight().maxSpeed() >= Bodies.preview(whole, access).stats().flight().maxSpeed(), "the drive half is slower than the whole Titan: " + half.stats().flight().maxSpeed());
        helper.assertTrue(!BodySplit.canSplit(parts.rest(), drive), "a saucer can split again");
        BodyData back = BodySplit.join(parts.rest(), parts.half());
        helper.assertTrue(back.sections().size() == whole.sections().size() && back.modules().size() == whole.modules().size(), "parts went missing");
        helper.assertTrue(back.equals(whole), "it did not join up as it was");
        helper.succeed();
    }

    private static com.voidreclaimer.link.BodyHost halfOf(net.minecraft.server.level.ServerPlayer player) {
        var known = com.voidreclaimer.link.Links.state(player).shells();
        return (com.voidreclaimer.link.BodyHost) player.serverLevel().getEntity(known.get(known.size() - 1).shell());
    }

    private static boolean close(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    /** The whole trip: apart, away, out of reach, back, and together, with every part, item and point of health and energy accounted for. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTitanSeparatesAndJoinsUpWithNothingLost(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(179_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BodyData whole = Bodies.preset(BuiltinBodies.TITAN);
            Bodies.store(player, whole);
            player.setHealth(player.getMaxHealth() * 0.5f);
            float health = player.getHealth();
            com.voidreclaimer.energy.EnergyData energy = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
            com.voidreclaimer.energy.Energy.update(player, new com.voidreclaimer.energy.EnergyData(energy.capacity() * 0.5f, energy.capacity(), false), true);
            float power = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy();
            player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));

            var result = com.voidreclaimer.network.SeparateBodyPayload.apply(player);
            helper.assertTrue(result == com.voidreclaimer.link.Links.Result.SEPARATED, "it did not separate: " + result);
            var half = halfOf(player);
            helper.assertTrue(half != null && half.role() == com.voidreclaimer.link.HostRole.SHELL && player.getUUID().equals(half.owner()), "no shell of the player's");
            helper.assertTrue(Bodies.view(half).chassis().equals(BuiltinBodies.CHASSIS.get(BuiltinBodies.TITAN_DRIVE)), "the shell is not the drive half");
            helper.assertTrue(Bodies.data(player).section("neck").isEmpty() && !Bodies.data(half).section("neck").isEmpty(), "the neck did not move");
            helper.assertTrue(player.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 7, "the cargo left the player");
            helper.assertTrue(close(player.getHealth() + half.getHealth(), health), "health went from " + health + " to " + player.getHealth() + " and " + half.getHealth());
            float apart = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy() + half.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy();
            helper.assertTrue(close(apart, power), "energy went from " + power + " to " + apart);
            var kept = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
            var given = half.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
            helper.assertTrue(close(kept.energy() / kept.capacity(), 0.5f) && close(given.energy() / given.capacity(), 0.5f),
                    "each half should keep half a charge: the saucer has " + kept.energy() + " of " + kept.capacity() + ", the drive half " + given.energy() + " of " + given.capacity());

            var up = new net.minecraft.world.phys.Vec3(0.0, 0.5, 0.0);
            helper.assertTrue(com.voidreclaimer.body.BoxCollision.move(player, up).move().equals(up), "the saucer is stuck in the drive half");

            var cargo = new net.minecraft.nbt.ListTag();
            player.getInventory().save(cargo);
            var carried = com.voidreclaimer.link.BodySnapshot.of(half);
            new com.voidreclaimer.link.BodySnapshot(carried.body(), carried.energy(), carried.tether(), cargo, 0, carried.health(), carried.effects()).applyTo(half);

            player.teleportTo(origin.getX() + 40.5, origin.getY(), origin.getZ() + 0.5);
            result = com.voidreclaimer.network.SeparateBodyPayload.apply(player);
            helper.assertTrue(result == com.voidreclaimer.link.Links.Result.NO_HALF_NEAR, "it joined from 40 blocks off: " + result);
            player.teleportTo(origin.getX() + 20.5, origin.getY(), origin.getZ() + 0.5);
            result = com.voidreclaimer.network.SeparateBodyPayload.apply(player);
            helper.assertTrue(result == com.voidreclaimer.link.Links.Result.REJOINED, "it did not join: " + result);

            BodyData back = Bodies.data(player);
            helper.assertTrue(back.sections().size() == whole.sections().size() && back.modules().size() == whole.modules().size(), "parts went missing: " + back.sections().keySet());
            helper.assertTrue(close(player.getHealth(), health), "health came back as " + player.getHealth() + ", not " + health);
            helper.assertTrue(close(player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy(), power), "energy came back as " + player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy());
            helper.assertTrue(back.pending().stream().filter(stack -> stack.is(net.minecraft.world.item.Items.DIAMOND)).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum() == 7, "what the half carried is lost: " + back.pending());
            helper.assertTrue(half.isRemoved(), "the shell stayed");
            helper.assertTrue(com.voidreclaimer.link.Links.state(player).known(half.getUUID()).filter(com.voidreclaimer.link.LinkState.KnownShell::gone).isPresent(), "an old copy could come back");
            helper.assertTrue(com.voidreclaimer.link.Links.state(player).outbox(half.getUUID()).isEmpty(), "the outbox could bring it back");
            helper.succeed();
        });
    }

    /**
     * A half whose neck has no core still separates, on the fallback store, and the charge is shared by the stores: each half keeps the
     * same share of what it can hold, and nothing is made or lost.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTitanWithAnEmptyNeckSeparatesOnTheFallbackStore(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(179_200, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BodyData.Mount neck = new BodyData.Mount("neck", com.voidreclaimer.api.body.ModuleKind.CORE, 0);
            Bodies.store(player, Bodies.preset(BuiltinBodies.TITAN).withModule(neck, net.minecraft.world.item.ItemStack.EMPTY));
            com.voidreclaimer.energy.EnergyData energy = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
            com.voidreclaimer.energy.Energy.update(player, new com.voidreclaimer.energy.EnergyData(energy.capacity() * 0.5f, energy.capacity(), false), true);
            float power = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy();

            var result = com.voidreclaimer.link.Links.separate(player);
            helper.assertTrue(result == com.voidreclaimer.link.Links.Result.SEPARATED, "a half with an empty neck did not separate: " + result);
            var half = halfOf(player);
            helper.assertTrue(half != null && Bodies.data(half).module(neck).isEmpty(), "the half is not the one with the empty neck");
            var kept = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
            var given = half.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
            helper.assertTrue(close(given.capacity(), Bodies.preview(Bodies.data(half), player.registryAccess()).stats().energyCapacity()) && given.capacity() > 0f
                    && given.capacity() < kept.capacity(), "the drive half's store is not the fallback: " + given.capacity() + " against the saucer's " + kept.capacity());
            helper.assertTrue(close(kept.energy() + given.energy(), power), "energy went from " + power + " to " + kept.energy() + " and " + given.energy());
            helper.assertTrue(close(given.energy() / given.capacity(), kept.energy() / kept.capacity()),
                    "the halves keep different shares: the saucer " + kept.energy() + " of " + kept.capacity() + ", the drive half " + given.energy() + " of " + given.capacity());
            helper.assertTrue(com.voidreclaimer.link.Links.separate(player) == com.voidreclaimer.link.Links.Result.REJOINED, "it did not join");
            helper.assertTrue(close(player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy(), power), "energy came back as "
                    + player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy());
            helper.succeed();
        });
    }

    /**
     * What the half carried comes home with the join: a stack it can read whole among the parts it hands back, and one it can't (a gone mod's
     * component) kept as saved beside them, never read stripped of that part or lost (extensibility rule 9).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aJoinKeepsWhatTheHalfCarriedThatItCantRead(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(179_600, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.TITAN));
            helper.assertTrue(com.voidreclaimer.link.Links.separate(player) == com.voidreclaimer.link.Links.Result.SEPARATED, "it did not separate");
            var half = halfOf(player);
            var registries = player.registryAccess();
            net.minecraft.nbt.ListTag carried = new net.minecraft.nbt.ListTag();
            net.minecraft.nbt.CompoundTag emerald = (net.minecraft.nbt.CompoundTag) new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 2).save(registries);
            emerald.putByte("Slot", (byte) 0);
            carried.add(emerald);
            net.minecraft.nbt.CompoundTag gold = (net.minecraft.nbt.CompoundTag) new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT).save(registries);
            net.minecraft.nbt.CompoundTag components = new net.minecraft.nbt.CompoundTag();
            components.putInt("gone_mod:affix", 1);
            gold.put("components", components);
            gold.putByte("Slot", (byte) 1);
            carried.add(gold);
            half.setItems(carried);
            helper.assertTrue(com.voidreclaimer.link.Links.separate(player) == com.voidreclaimer.link.Links.Result.REJOINED, "it did not join");
            BodyData body = Bodies.data(player);
            helper.assertTrue(body.pending().stream().anyMatch(stack -> stack.is(net.minecraft.world.item.Items.EMERALD))
                    && body.pending().stream().noneMatch(stack -> stack.is(net.minecraft.world.item.Items.GOLD_INGOT)), "the parts handed back are " + body.pending());
            helper.assertTrue(body.unread().pending().size() == 1 && body.unread().pending().get(0) instanceof net.minecraft.nbt.CompoundTag kept
                    && kept.getString("id").equals("minecraft:gold_ingot") && kept.getCompound("components").contains("gone_mod:affix") && !kept.contains("Slot"),
                    "what it can't read wasn't kept whole, as saved: " + body.unread().pending());
            helper.succeed();
        });
    }

    /** A heavy body gains less in a tick than vanilla's smallest speed, which would zero it every tick: a body that heavy never starts. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHeavyBodyCanStartFromRest(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(180_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setDeltaMovement(0.002, 0.002, 0.002);
            player.aiStep();
            helper.assertTrue(player.getDeltaMovement().length() > 0.003, "a slow start was zeroed: " + player.getDeltaMovement());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A key that can't join leaves the player flying: flying a half with a Drone at home, it does nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aJoinThatCantWorkDoesNotWake(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(180_200, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.TITAN));
            com.voidreclaimer.link.Links.separate(player);
            var half = halfOf(player);
            Bodies.store(player, Bodies.starter());
            helper.assertTrue(com.voidreclaimer.link.Links.link(player, half) == com.voidreclaimer.link.Links.Result.LINKED, "no link");
            var result = com.voidreclaimer.link.Links.separate(player);
            helper.assertTrue(result == com.voidreclaimer.link.Links.Result.NO_HALF_NEAR, "the key said " + result);
            helper.assertTrue(com.voidreclaimer.link.Links.state(player).linked(), "the key woke the player for nothing");
            com.voidreclaimer.link.Links.wake(player);
            player.serverLevel().getEntitiesOfClass(com.voidreclaimer.link.BodyHost.class, player.getBoundingBox().inflate(32.0)).forEach(com.voidreclaimer.link.BodyHost::discard);
            helper.succeed();
        });
    }

    /** A part fitted where the half goes would be lost under it, so the join says no. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPartInTheHalfsPlaceStopsTheJoin(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(179_400, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.TITAN));
            com.voidreclaimer.network.SeparateBodyPayload.apply(player);
            var half = halfOf(player);
            Bodies.store(player, Bodies.data(player).withSection("neck", new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.TITAN_NECK.get())));
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            helper.assertTrue(!com.voidreclaimer.body.BodySplit.canJoin(Bodies.data(player), Bodies.data(half)), "it could join over a part");
            helper.assertTrue(!half.isRemoved(), "the half went");
            Bodies.store(player, Bodies.data(player).withSection("neck", net.minecraft.world.item.ItemStack.EMPTY));
            helper.assertTrue(com.voidreclaimer.network.SeparateBodyPayload.apply(player) == com.voidreclaimer.link.Links.Result.REJOINED, "it did not join with the part gone");
            helper.succeed();
        });
    }

    /** A listener can stop a body coming apart, and stop it going back. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aListenerCanStopASeparation(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(179_800, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.TITAN));
            player.addTag(TestEventListeners.REFUSE_SEPARATION);
            helper.assertTrue(com.voidreclaimer.link.Links.separate(player) == com.voidreclaimer.link.Links.Result.CANCELLED, "the listener was ignored");
            helper.assertTrue(!Bodies.data(player).section("neck").isEmpty(), "the body changed anyway");
            player.removeTag(TestEventListeners.REFUSE_SEPARATION);
            helper.assertTrue(com.voidreclaimer.link.Links.separate(player) == com.voidreclaimer.link.Links.Result.SEPARATED, "it did not separate");
            player.addTag(TestEventListeners.REFUSE_SEPARATION);
            helper.assertTrue(com.voidreclaimer.link.Links.separate(player) == com.voidreclaimer.link.Links.Result.CANCELLED, "the listener was ignored at the join");
            player.removeTag(TestEventListeners.REFUSE_SEPARATION);
            helper.assertTrue(com.voidreclaimer.link.Links.separate(player) == com.voidreclaimer.link.Links.Result.REJOINED, "it did not join");
            helper.succeed();
        });
    }

    /** The chassis file is what the game reads, and the half has to be in it. */
    @GameTest(template = "empty")
    public static void theDriveHalfIsInTheChassisRegistry(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS);
        Chassis drive = registry.get(BuiltinBodies.TITAN_DRIVE);
        helper.assertTrue(drive != null && drive.halfOf().filter("titan"::equals).isPresent(), "no half in the registry");
        helper.assertTrue(drive.socket("nacelle_l") != null && drive.socket("saucer") == null, "the half has the wrong sockets");
        helper.succeed();
    }
}
