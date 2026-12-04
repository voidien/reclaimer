package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.SchematicItem;
import com.voidreclaimer.replicator.MilestoneCriteria;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a wreck teaches. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SchematicGameTests {
    private static final int ROLLS = 60;

    private SchematicGameTests() {}

    private static List<ItemStack> roll(ServerLevel level, ResourceKey<LootTable> table, @Nullable ServerPlayer player) {
        LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO);
        if (player != null) {
            params.withParameter(LootContextParams.THIS_ENTITY, player);
        }
        return level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(params.create(LootContextParamSets.CHEST));
    }

    /** Used once, it teaches for good and is gone. Known already, it stays. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSchematicTeachesOnce(GameTestHelper helper) {
        BlockPos at = new BlockPos(202_000, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.PAINT_MIND_BLACK), "known before it was found");
                player.setItemInHand(InteractionHand.MAIN_HAND, SchematicItem.of(ModItems.SCHEMATIC.get(), Milestones.PAINT_MIND_BLACK));
                ModItems.SCHEMATIC.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
                helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.PAINT_MIND_BLACK), "it taught nothing");
                helper.assertTrue(player.getMainHandItem().isEmpty(), "it was not used up");
                Replicator.checkMilestones(player);
                helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.PAINT_MIND_BLACK), "the check took it away");
                player.setItemInHand(InteractionHand.MAIN_HAND, SchematicItem.of(ModItems.SCHEMATIC.get(), Milestones.PAINT_MIND_BLACK));
                ModItems.SCHEMATIC.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
                helper.assertFalse(player.getMainHandItem().isEmpty(), "a known one was spent");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Nothing but a schematic reaches what it teaches. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void onlyASchematicTeaches(GameTestHelper helper) {
        BlockPos at = new BlockPos(202_432, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                Replicator.checkMilestones(player);
                for (Milestones.Entry entry : Milestones.all(player.registryAccess())) {
                    if (entry.milestone().criterion() instanceof MilestoneCriteria.Taught) {
                        helper.assertFalse(Replicator.data(player).isUnlocked(entry.key()), entry.key() + " came by itself");
                    }
                }
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A wreck's prize holds what that wreck can teach and the finder doesn't know, and Void Alloy once nothing is left. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPrizeTeachesWhatYouDontKnow(GameTestHelper helper) {
        BlockPos at = new BlockPos(202_800, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                java.util.Set<ResourceKey<Milestone>> seen = new java.util.HashSet<>();
                for (int i = 0; i < ROLLS; i++) {
                    roll(space, BuiltinRelics.MIND_HUGE_PRIZE, player).stream().map(SchematicItem::taught).filter(java.util.Objects::nonNull).forEach(seen::add);
                }
                helper.assertTrue(seen.contains(Milestones.PAINT_MIND_BLACK) && seen.contains(Milestones.PAINT_HAZARD_STRIPES), "taught " + seen);
                helper.assertFalse(seen.contains(Milestones.PAINT_FUGITIVE_RUST) || seen.contains(Milestones.PAINT_ARK_WHITE), "an AI wreck taught a ship's paint: " + seen);
                java.util.Set<ResourceKey<Milestone>> large = new java.util.HashSet<>();
                java.util.Set<ResourceKey<Milestone>> huge = new java.util.HashSet<>();
                for (int i = 0; i < ROLLS; i++) {
                    roll(space, BuiltinRelics.SHIP_LARGE_PRIZE, player).stream().map(SchematicItem::taught).filter(java.util.Objects::nonNull).forEach(large::add);
                    roll(space, BuiltinRelics.SHIP_HUGE_PRIZE, player).stream().map(SchematicItem::taught).filter(java.util.Objects::nonNull).forEach(huge::add);
                }
                helper.assertFalse(large.contains(Milestones.PAINT_ARK_WHITE), "Ark White in a large wreck");
                helper.assertTrue(huge.contains(Milestones.PAINT_ARK_WHITE), "no Ark White in a huge wreck: " + huge);

                Replicator.grant(player, Milestones.PAINT_MIND_BLACK);
                for (int i = 0; i < ROLLS; i++) {
                    helper.assertTrue(roll(space, BuiltinRelics.MIND_HUGE_PRIZE, player).stream().noneMatch(stack -> Milestones.PAINT_MIND_BLACK.equals(SchematicItem.taught(stack))), "it taught what is known");
                }
                seen.forEach(key -> Replicator.grant(player, key));
                for (int i = 0; i < ROLLS; i++) {
                    List<ItemStack> items = roll(space, BuiltinRelics.MIND_HUGE_PRIZE, player);
                    helper.assertTrue(items.stream().noneMatch(stack -> stack.is(ModItems.SCHEMATIC.get())), "a schematic with nothing left to teach: " + items);
                    helper.assertTrue(items.stream().mapToInt(stack -> stack.is(ModMaterials.VOID_ALLOY.get()) ? stack.getCount() : 0).sum() >= 5, "no alloy in its place: " + items);
                }
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** About one medium wreck in three holds a schematic. */
    @GameTest(template = "empty")
    public static void aMediumWreckSometimesHoldsOne(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int rolls = 600;
        int found = 0;
        for (int i = 0; i < rolls; i++) {
            found += roll(space, BuiltinRelics.SHIP_MEDIUM_PRIZE, null).stream().anyMatch(stack -> stack.is(ModItems.SCHEMATIC.get())) ? 1 : 0;
        }
        helper.assertTrue(found > rolls / 5 && found < rolls / 2, found + " of " + rolls);
        helper.succeed();
    }
}
