package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.core.DeathMarker;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorLogic;
import net.minecraft.world.level.GameRules;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What kills a body the way a black hole's edge does ({@code #void_reclaimer:leaves_no_wreck}) leaves nothing of it: no wreck, no outbox,
 * no death marker, and its items gone with it, for the main body, a shell being flown and a parked one.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GoneForGoodGameTests {
    private GoneForGoodGameTests() {}

    /** A test pack recipe that takes items as well as dust (5 metallic). */
    private static final net.minecraft.resources.ResourceLocation ITEMS_TOO =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "replicator/items_too");

    private static DamageSource blackHole(ServerLevel level) {
        return level.damageSources().source(ModDamageTypes.BLACK_HOLE);
    }

    /** Neither a wreck nor anything dropped near {@code at}, XP included. */
    private static void nothingLeftNear(GameTestHelper helper, ServerLevel level, Vec3 at) {
        AABB around = new AABB(at, at).inflate(32.0);
        helper.assertTrue(level.getEntitiesOfClass(BodyHost.class, around).isEmpty(), "a wreck was left");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, around).isEmpty(), "items fell on the floor");
        helper.assertTrue(level.getEntitiesOfClass(ExperienceOrb.class, around).isEmpty(), "XP was dropped");
    }

    private static void mainBodyLeavesNothing(GameTestHelper helper, ServerPlayer player, ServerLevel space, DamageSource source) {
        Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
        player.getInventory().setItem(3, new ItemStack(Items.IRON_INGOT, 5));
        player.getInventory().armor.set(0, new ItemStack(Items.IRON_BOOTS));
        // Five levels a death would drop as XP (without the game rule that keeps inventories).
        player.setExperienceLevels(5);
        Vec3 at = player.position();
        // Vanilla leaves a player invulnerable until the client says it has changed dimension, and a test player never says so.
        player.hasChangedDimension();
        // And for its first three seconds, which only a damage that bypasses invulnerability (a black hole's) gets past: not the pack's.
        TestPlayers.endSpawnProtection(player);
        player.hurt(source, Float.MAX_VALUE);
        helper.assertTrue(player.isDeadOrDying(), "the player is not dead");
        helper.assertTrue(TestEventListeners.WRECKS.remove(player.getUUID()) == null, "an event said a body was wrecked");
        helper.assertTrue(TestEventListeners.GONE.remove(player.getUUID()), "no event said the main body is gone");
        LinkState state = Links.state(player);
        helper.assertTrue(state.outboxes().isEmpty(), "the body went in the outbox");
        helper.assertTrue(state.shells().isEmpty(), "the list has a wreck: " + state.shells());
        helper.assertTrue(player.getInventory().isEmpty(), "the player still has items");
        helper.assertTrue(Bodies.data(player).equals(Bodies.starter(IssuedParts.current(player))), "the player is not in a new starter body");
        helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).equals(DeathMarker.NONE), "a death marker points at nothing: " + player.getData(ModAttachments.DEATH_MARKER));
        nothingLeftNear(helper, space, at);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMainBodyABlackHoleTakesLeavesNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(281_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            DamageSource source = blackHole(space);
            helper.assertTrue(source.is(ModTags.LEAVES_NO_WRECK), "a black hole's damage is not in #void_reclaimer:leaves_no_wreck");
            // A job paid with items and dust: the items go with the body, not on the floor, and the dust comes back as at any death.
            Replicator.store(player, ReplicatorData.EMPTY.withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(10, 0, 0, 0));
            player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new ItemStack(Items.OAK_PLANKS, 1));
            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.QUEUED, "not queued");
            float paid = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
            mainBodyLeavesNothing(helper, player, space, source);
            helper.assertTrue(Replicator.data(player).jobs().isEmpty(), "the job is still queued");
            helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) > paid, "the job's dust did not come back: "
                    + player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) + " after " + paid);
            helper.assertTrue(source.getLocalizedDeathMessage(player).getContents() instanceof TranslatableContents words
                    && words.getKey().equals("death.attack.void_reclaimer.black_hole"), "the death message is " + source.getLocalizedDeathMessage(player).getString());
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A mob a black hole kills leaves nothing either: no loot and no XP, though a player hurt it last (black holes Phase 2, PR 7). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMobABlackHoleKillsLeavesNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(283_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Vec3 middle = Vec3.atCenterOf(origin);
            BlackHoles.Hole near = BlackHoles.nearest(space, middle, 1);
            helper.assertTrue(near == null || near.centre().distanceTo(middle) > near.edge() + 100.0, "a black hole is near the test's spot: " + near);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.x, middle.y, middle.z);
            Cow cow = EntityType.COW.create(space);
            cow.moveTo(middle.x, middle.y, middle.z + 4.0, 0, 0);
            space.addFreshEntity(cow);
            Vec3 at = cow.position();
            helper.startSequence()
                    // A mob drops XP only when a player hurt it in the last few seconds, counted from its own tick count.
                    .thenIdle(5)
                    .thenExecute(() -> {
                        cow.setLastHurtByPlayer(player);
                        cow.hurt(blackHole(space), Float.MAX_VALUE);
                        helper.assertTrue(cow.isDeadOrDying(), "the cow is not dead");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(cow.isRemoved(), "the cow's death has not played out"))
                    .thenExecute(() -> {
                        try {
                            nothingLeftNear(helper, space, at);
                        } finally {
                            player.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(player);
                        }
                        helper.succeed();
                    });
        });
    }

    /** With the game rule that keeps inventories, a black hole's edge keeps the main body too, as any death does. The rule's own batch. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "keep_inventory")
    public static void keepingInventoriesKeepsTheMainBodyAtTheEdge(GameTestHelper helper) {
        BlockPos origin = new BlockPos(282_600, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
            var body = Bodies.data(player);
            player.getInventory().setItem(3, new ItemStack(Items.IRON_INGOT, 5));
            player.hasChangedDimension();
            GameRules.BooleanValue rule = space.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
            rule.set(true, space.getServer());
            try {
                player.hurt(blackHole(space), Float.MAX_VALUE);
            } finally {
                rule.set(false, space.getServer());
            }
            helper.assertTrue(player.isDeadOrDying(), "the player is not dead");
            helper.assertFalse(TestEventListeners.GONE.remove(player.getUUID()), "an event said the main body is gone");
            helper.assertTrue(Bodies.data(player).equals(body), "the body was lost");
            helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 5, "the inventory was lost");
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** The tag is a pack's to edit: the test pack puts {@code minecraft:cramming} in it, and that leaves nothing either. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPacksDamageTypeInTheTagLeavesNoWreck(GameTestHelper helper) {
        BlockPos origin = new BlockPos(282_200, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            DamageSource cramming = space.damageSources().cramming();
            helper.assertTrue(cramming.is(ModTags.LEAVES_NO_WRECK), "the test pack's cramming is not in the tag");
            // A full inventory and a stick in the crafting grid: the grid goes with the body too, though nothing has room for it.
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                player.getInventory().items.set(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            player.inventoryMenu.getCraftSlots().setItem(0, new ItemStack(Items.STICK));
            mainBodyLeavesNothing(helper, player, space, cramming);
            helper.assertTrue(player.inventoryMenu.getCraftSlots().isEmpty(), "the crafting grid kept its stick");
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A shell being flown that a black hole takes is not put back: the mind goes home with its own items, the shell and what it
     * carried are gone, and the list marks it gone (with no outbox, an old copy of it on the disk is then left over:
     * {@code LinkLedgerGameTests}' {@code aShellDestroyedForGoodDoesNotComeBack}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFlownShellABlackHoleTakesIsGoneForGood(GameTestHelper helper) {
        BlockPos origin = new BlockPos(281_400, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 2));
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 6.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            UUID id = shell.getUUID();
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            player.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 3));
            Vec3 lostAt = player.position();
            player.hurt(blackHole(space), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "still in the shell"))
                    .thenExecute(() -> {
                        helper.assertTrue(player.isAlive(), "the mind did not wake");
                        helper.assertTrue(TestEventListeners.LINK_EVENTS.getOrDefault(player.getUUID(), List.of()).equals(List.of("started", "ended BODY_LOST gone")),
                                "reported " + TestEventListeners.LINK_EVENTS.get(player.getUUID()));
                        helper.assertTrue(space.getEntity(id) == null, "the shell was put back");
                        LinkState state = Links.state(player);
                        helper.assertTrue(state.outbox(id).isEmpty(), "the shell is in the outbox");
                        helper.assertTrue(state.known(id).filter(LinkState.KnownShell::gone).isPresent(), "the list does not say it is gone: " + state.known(id));
                        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 2, "the main body lost its own items");
                        helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 0, "the shell's items came home");
                        nothingLeftNear(helper, space, lostAt);
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.succeed();
                    });
        });
    }

    /** A parked shell, or a wreck, that a black hole takes goes from the world and is marked gone; it leaves no wreck. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aParkedShellABlackHoleTakesLeavesNoWreck(GameTestHelper helper) {
        BlockPos origin = new BlockPos(281_800, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 6.0), HostRole.SHELL, Bodies.starter(), player.getUUID());
            UUID id = shell.getUUID();
            Vec3 at = shell.position();
            shell.hurt(blackHole(space), Float.MAX_VALUE);
            helper.assertTrue(shell.role() == HostRole.SHELL, "it became a " + shell.role());
            // A body that dies goes from the world when its death has played out, as any mob's does.
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(shell.isRemoved(), "the shell is still there as a " + shell.role()))
                    .thenExecute(() -> {
                        helper.assertTrue(Links.state(player).known(id).filter(LinkState.KnownShell::gone).isPresent(), "the list does not say it is gone: " + Links.state(player).known(id));
                        nothingLeftNear(helper, space, at);
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.succeed();
                    });
        });
    }
}
