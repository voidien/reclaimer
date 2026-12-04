package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.fabricator.DustLinks;
import com.voidreclaimer.fabricator.DustOwed;
import com.voidreclaimer.fabricator.DustPay;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.fabricator.FabricatorRules.Result;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.replicator.DustCost;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Fabricator pays the dust of a job nobody queued by hand (a computer's, or a standing order's) from the reserve of the player who
 * placed it, when they stand near it, after the tanks (the owner's answers of 2026-11-14, "If I am near it, it can pull from a body or
 * shell", and of 2026-11-15, only the player who placed it). The suite runs with
 * the range at 0 ({@link TestEventListeners}), so the test sets it, in a batch of its own. What a player paid goes back to that player
 * when the job is cancelled, broken or can't be finished, and what a tank paid goes back to a tank and to no player ({@code JobDust}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorBodyDustGameTests {
    /** Two iron ingots and five Metallic dust make two chains, with no milestone ({@code gametest_pack}). */
    private static final ResourceLocation DUSTY = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "fabricator/dusty");

    private static float body(ServerPlayer player) {
        return player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
    }

    private static float inTank(DustTankBlockEntity tank) {
        return tank.held().get(DustKinds.METALLIC);
    }

    private static void refill(ChestBlockEntity chest) {
        chest.clearContent();
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
    }

    /** A job's note of who paid how much of its dust, as one line for a failure message. */
    private static String shares(FabricatorJob job) {
        return job.fromPlayers().toString();
    }

    /** What the player's reserve paid of the job's Metallic, or 0 when the job has no note of them. */
    private static float paidBy(FabricatorJob job, ServerPlayer player) {
        DustCost share = job.fromPlayers().get(player.getUUID());
        return share == null ? 0f : share.get(DustKinds.METALLIC);
    }

    /**
     * Everything a test of who pays and who is paid back stands on: a Fabricator at {@code pos}, two iron ingots in a chest east of it, a
     * Dust Tank west of it, and a survival player a block and a half above it. {@link #close} takes it down again.
     */
    private record Rig(ServerLevel level, BlockPos pos, FabricatorBlockEntity fabricator, ChestBlockEntity chest, DustTankBlockEntity tank, ServerPlayer player) {
        void close() {
            TestPlayers.remove(player);
            // Emptied first, so the tank leaves no spill behind for a kept test world (VR_KEEP_WORLD).
            if (level.getBlockEntity(pos.west()) instanceof DustTankBlockEntity left) {
                left.clearContent();
            }
            level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5)).forEach(Entity::discard);
        }
    }

    /** The rig, with {@code inTank} Metallic dust in its tank and {@code carried} in the player's reserve. */
    private static Rig open(GameTestHelper helper, BlockPos pos, float inTank, float carried) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
        FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
        level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 2);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos.east());
        refill(chest);
        level.setBlock(pos.west(), ModBlocks.DUST_TANK.get().defaultBlockState(), 2);
        DustTankBlockEntity tank = (DustTankBlockEntity) level.getBlockEntity(pos.west());
        if (inTank > 0f) {
            tank.dustSource().give(Map.of(DustKinds.METALLIC, inTank), false);
        }
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
        player.setData(ModAttachments.DUST, DustData.of(carried, 0f, 0f, 0f));
        // Only the player who placed the Fabricator pays: this player did.
        fabricator.setOwner(player.getUUID());
        return new Rig(level, pos, fabricator, chest, tank, player);
    }

    private interface Scene {
        void run(Rig rig);
    }

    /**
     * Runs {@code body} on a rig with the range at 2 (the player, 1.5 blocks off, is in reach), and then puts the range back and takes the
     * rig down, whatever the body did.
     */
    private static void scene(GameTestHelper helper, BlockPos pos, float inTank, float carried, Scene body) {
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            Rig rig = open(helper, pos, inTank, carried);
            int was = Config.FABRICATOR_BODY_DUST_RANGE.get();
            try {
                Config.FABRICATOR_BODY_DUST_RANGE.set(2);
                body.run(rig);
            } finally {
                Config.FABRICATOR_BODY_DUST_RANGE.set(was);
                rig.close();
            }
            helper.succeed();
        });
    }

    /** {@code job} as a save holds it. */
    private static CompoundTag saved(ServerLevel level, FabricatorJob job) {
        return (CompoundTag) FabricatorJob.CODEC.encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), job).getOrThrow();
    }

    /** Puts a saved job at the back of the Fabricator's queue the way a world load would: no test is let into the Fabricator's own way in. */
    private static void plant(ServerLevel level, FabricatorBlockEntity fabricator, CompoundTag job) {
        CompoundTag tag = fabricator.saveCustomOnly(level.registryAccess());
        ListTag jobs = tag.getList("jobs", Tag.TAG_COMPOUND);
        jobs.add(job);
        tag.put("jobs", jobs);
        fabricator.loadCustomOnly(tag, level.registryAccess());
    }

    /** An item from a mod that has gone, as a save holds it: the game can't read it. */
    private static CompoundTag goneItem(String id) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        item.putInt("count", 1);
        return item;
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void aPlayerStandingNearPaysTheDustOfAComputersJobAfterTheTanks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(605_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 2);
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos.east());
            refill(chest);
            // A player a block and a half off, with 20 Metallic dust.
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.setData(ModAttachments.DUST, DustData.of(20f, 0f, 0f, 0f));
            fabricator.setOwner(player.getUUID());
            int was = Config.FABRICATOR_BODY_DUST_RANGE.get();
            try {
                // With the range at 0, or short of the player, a computer has no dust.
                Config.FABRICATOR_BODY_DUST_RANGE.set(0);
                Result none = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(none == Result.MISSING_DUST && body(player) == 20f && chest.getItem(0).getCount() == 2, "range 0: " + none + ", dust " + body(player));
                Config.FABRICATOR_BODY_DUST_RANGE.set(1);
                helper.assertTrue(StorageCrafting.craft(level, fabricator, DUSTY, true) == Result.MISSING_DUST && body(player) == 20f, "a player 1.5 blocks off, range 1");
                // In reach, the player pays: 5 Metallic, and the question takes nothing.
                Config.FABRICATOR_BODY_DUST_RANGE.set(2);
                helper.assertTrue(StorageCrafting.craft(level, fabricator, DUSTY, false) == Result.QUEUED && body(player) == 20f, "a question took dust: " + body(player));
                Result paid = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(paid == Result.QUEUED && body(player) == 15f && chest.getItem(0).isEmpty() && fabricator.jobs().size() == 1 && fabricator.jobs().get(0).owner().isEmpty(),
                        "a player in reach: " + paid + ", dust " + body(player) + " (want 15), jobs " + fabricator.jobs().size());
                helper.assertTrue(paidBy(fabricator.jobs().get(0), player) == 5f, "the job should note the 5 the player paid: " + shares(fabricator.jobs().get(0)));
                // A cancel gives the player the dust they paid back, whether or not a tank has room.
                helper.assertTrue(fabricator.cancelIntoOutput(0) && body(player) == 20f && fabricator.jobs().isEmpty(), "a cancel: dust " + body(player) + " (want 20)");
                // A spectator is no source.
                refill(chest);
                player.setGameMode(GameType.SPECTATOR);
                Result spectator = StorageCrafting.craft(level, fabricator, DUSTY, true);
                player.setGameMode(GameType.SURVIVAL);
                helper.assertTrue(spectator == Result.MISSING_DUST && body(player) == 20f, "a spectator paid: " + spectator + ", dust " + body(player));
                // A tank touching the Fabricator pays first, and gets the dust back.
                level.setBlock(pos.west(), ModBlocks.DUST_TANK.get().defaultBlockState(), 2);
                DustTankBlockEntity tank = (DustTankBlockEntity) level.getBlockEntity(pos.west());
                tank.dustSource().give(Map.of(DustKinds.METALLIC, 20f), false);
                Result tanked = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(tanked == Result.QUEUED && inTank(tank) == 15f && body(player) == 20f,
                        "the tank pays first: " + tanked + ", tank " + inTank(tank) + ", player " + body(player));
                helper.assertTrue(fabricator.jobs().get(0).fromPlayers().isEmpty(), "the tank paid it all, so no player is noted: " + shares(fabricator.jobs().get(0)));
                helper.assertTrue(fabricator.cancelIntoOutput(0) && inTank(tank) == 20f && body(player) == 20f, "a cancel gives it back to the tank");
                // Short in the tank, the player pays the rest: 5 are asked, the tank holds 3 and gives all 3, the player's reserve gives the other 2.
                tank.dustSource().take(Map.of(DustKinds.METALLIC, 17f), false);
                refill(chest);
                Result rest = StorageCrafting.craft(level, fabricator, DUSTY, true);
                helper.assertTrue(rest == Result.QUEUED && inTank(tank) == 0f && body(player) == 18f,
                        "tank and player together: " + rest + ", tank " + inTank(tank) + " (want 0), player " + body(player) + " (want 18)");
                helper.assertTrue(fabricator.jobs().get(0).fromPlayers().size() == 1 && paidBy(fabricator.jobs().get(0), player) == 2f,
                        "the job should note the 2 the player paid: " + shares(fabricator.jobs().get(0)));
                helper.assertTrue(fabricator.cancelIntoOutput(0), "the last cancel was refused");
            } finally {
                Config.FABRICATOR_BODY_DUST_RANGE.set(was);
                TestPlayers.remove(player);
            }
            level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5)).forEach(Entity::discard);
            helper.succeed();
        });
    }

    /**
     * Only the player who placed the Fabricator pays (the owner's answer of 2026-11-15), however near another stands: a bystander
     * nearer than the placer pays nothing; a Fabricator with no saved placer takes no player's dust; a placer out of reach pays
     * nothing, and a bystander in reach does not pay in their place.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void onlyThePlayerWhoPlacedTheFabricatorPaysItsDust(GameTestHelper helper) {
        scene(helper, new BlockPos(607_800, 80, 0), 0f, 20f, rig -> {
            // A bystander 0.5 blocks from the Fabricator's middle, nearer than the placer (1.5), with dust of their own.
            ServerPlayer bystander = TestPlayers.survivalInDeepSpace(helper, rig.pos().getX() + 0.5, rig.pos().getY() + 1, rig.pos().getZ() + 0.5);
            bystander.setData(ModAttachments.DUST, DustData.of(20f, 0f, 0f, 0f));
            try {
                // Both in reach (range 2): the placer pays, the nearer bystander does not.
                Result placer = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
                helper.assertTrue(placer == Result.QUEUED && body(rig.player()) == 15f && body(bystander) == 20f,
                        "the placer pays: " + placer + ", placer " + body(rig.player()) + " (want 15), bystander " + body(bystander) + " (want 20)");
                helper.assertTrue(paidBy(rig.fabricator().jobs().get(0), rig.player()) == 5f && paidBy(rig.fabricator().jobs().get(0), bystander) == 0f,
                        "the job notes only the placer: " + shares(rig.fabricator().jobs().get(0)));
                helper.assertTrue(rig.fabricator().cancelIntoOutput(0) && body(rig.player()) == 20f && body(bystander) == 20f, "a cancel gives the placer's 5 back");
                // Someone else placed it: then the bystander is the one who pays.
                refill(rig.chest());
                rig.fabricator().setOwner(bystander.getUUID());
                Result other = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
                helper.assertTrue(other == Result.QUEUED && body(bystander) == 15f && body(rig.player()) == 20f,
                        "the new placer pays: " + other + ", bystander " + body(bystander) + " (want 15), the first player " + body(rig.player()) + " (want 20)");
                helper.assertTrue(rig.fabricator().cancelIntoOutput(0) && body(bystander) == 20f, "a cancel gives the bystander's 5 back");
                // No saved placer: nobody's reserve is touched, though both stand in reach.
                refill(rig.chest());
                rig.fabricator().setOwner(null);
                Result nobody = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
                helper.assertTrue(nobody == Result.MISSING_DUST && body(rig.player()) == 20f && body(bystander) == 20f && rig.chest().getItem(0).getCount() == 2,
                        "no placer: " + nobody + ", players " + body(rig.player()) + " and " + body(bystander) + " (want 20 each)");
                // The placer out of reach (range 1: 1.5 blocks off) and the bystander in it (0.5): nobody pays.
                rig.fabricator().setOwner(rig.player().getUUID());
                Config.FABRICATOR_BODY_DUST_RANGE.set(1);
                Result away = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
                helper.assertTrue(away == Result.MISSING_DUST && body(rig.player()) == 20f && body(bystander) == 20f,
                        "the placer out of reach: " + away + ", players " + body(rig.player()) + " and " + body(bystander) + " (want 20 each)");
                // A range of 0 is "never", even for the placer standing in the very middle of the Fabricator.
                rig.player().setPos(rig.pos().getX() + 0.5, rig.pos().getY() + 0.5, rig.pos().getZ() + 0.5);
                Config.FABRICATOR_BODY_DUST_RANGE.set(0);
                Result never = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
                helper.assertTrue(never == Result.MISSING_DUST && body(rig.player()) == 20f,
                        "range 0 with the placer in the middle: " + never + ", dust " + body(rig.player()) + " (want 20)");
                Config.FABRICATOR_BODY_DUST_RANGE.set(1);
                Result middle = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
                helper.assertTrue(middle == Result.QUEUED && body(rig.player()) == 15f,
                        "the placer in the middle with a range of 1: " + middle + ", dust " + body(rig.player()) + " (want 15)");
            } finally {
                TestPlayers.remove(bystander);
            }
        });
    }

    /**
     * {@code fabricator info <pos>} (p1116-fabricator-info): the rig's Fabricator, given a standing order and a job the tank and its placer
     * paid, reads in sections: its placer, both modes, no push yet, the order, the tank on its west side and then the placer in reach, and
     * the job, queued by no player, with the placer's share of its dust. A spot with no Fabricator says so.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void theFabricatorInfoReadsItsSections(GameTestHelper helper) {
        scene(helper, new BlockPos(609_000, 80, 0), 3f, 20f, rig -> {
            helper.assertTrue(rig.fabricator().setOrder(new com.voidreclaimer.fabricator.StockOrder(DUSTY, 4), 8), "the standing order was refused");
            Result paid = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
            helper.assertTrue(paid == Result.QUEUED, "the job was not queued: " + paid);
            BlockPos pos = rig.pos();
            String name = rig.player().getScoreboardName();
            String info = String.join("\n", AeronauticsGameTests.command(rig.level().getServer(), rig.level(), pos,
                    "void_reclaimer fabricator info " + pos.getX() + " " + pos.getY() + " " + pos.getZ()));
            for (String part : List.of("placed by " + name, "Modes: pay from both, output to slots", "Last push: none since it loaded",
                    "Standing orders: 1", "keep 4 of " + DUSTY, "Dust sources: 2", "found on its west side", "its placer " + name + ", within 2 blocks, pays last",
                    "Jobs: 1", "queued by no player", "players paid " + name + " metallic 2, blocks the rest")) {
                helper.assertTrue(info.contains(part), "fabricator info did not say \"" + part + "\": " + info);
            }
            String none = String.join("\n", AeronauticsGameTests.command(rig.level().getServer(), rig.level(), pos,
                    "void_reclaimer fabricator info " + pos.getX() + " " + (pos.getY() + 3) + " " + pos.getZ()));
            helper.assertTrue(none.contains("No Fabricator at"), "a spot with no Fabricator reads: " + none);
        });
    }

    /**
     * A cancel gives each payer their own share back: what the tank paid goes into the tank, what the player's reserve paid goes to that
     * player, however far off they have walked since. Before this every part of the job's dust went to the first source with room for all
     * of it, so the tank took the player's share.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void aCancelGivesEachPayerTheirOwnShareBack(GameTestHelper helper) {
        scene(helper, new BlockPos(606_400, 80, 0), 3f, 20f, rig -> {
            // The tank holds 3 of the 5 Metallic the job takes and gives them all; the player's reserve gives the other 2.
            Result paid = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
            helper.assertTrue(paid == Result.QUEUED && inTank(rig.tank()) == 0f && body(rig.player()) == 18f,
                    "the tank and then the player pay: " + paid + ", tank " + inTank(rig.tank()) + ", player " + body(rig.player()));
            FabricatorJob job = rig.fabricator().jobs().get(0);
            helper.assertTrue(job.fromPlayers().size() == 1 && paidBy(job, rig.player()) == 2f && job.dust().get(DustKinds.METALLIC) == 5f,
                    "the job's note of who paid what: " + shares(job) + ", its dust " + job.dust().amounts());
            // The player walks off: the range no longer reaches them. What they paid is theirs all the same.
            Config.FABRICATOR_BODY_DUST_RANGE.set(0);
            helper.assertTrue(rig.fabricator().cancelIntoOutput(0) && rig.fabricator().jobs().isEmpty(), "the cancel was refused");
            helper.assertTrue(inTank(rig.tank()) == 3f && body(rig.player()) == 20f,
                    "each payer's own share: tank " + inTank(rig.tank()) + " (want 3), player " + body(rig.player()) + " (want 20)");
        });
    }

    /**
     * What a tank paid never goes to a player who happens to stand near: with the tank full, the cancel is refused, and the player's
     * reserve is as it was. With room in the tank again it goes through, and the tank has it all back.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void aCancelNeverGivesATanksDustToABystander(GameTestHelper helper) {
        scene(helper, new BlockPos(606_600, 80, 0), 5f, 20f, rig -> {
            Result paid = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
            helper.assertTrue(paid == Result.QUEUED && inTank(rig.tank()) == 0f && body(rig.player()) == 20f && rig.fabricator().jobs().get(0).fromPlayers().isEmpty(),
                    "the tank pays all 5: " + paid + ", tank " + inTank(rig.tank()) + ", player " + body(rig.player()));
            // Meanwhile the tank fills up (a pipe, or someone with a full reserve): nothing has room for the 5.
            float capacity = DustTankBlockEntity.capacity();
            rig.tank().dustSource().give(Map.of(DustKinds.METALLIC, capacity), false);
            helper.assertTrue(Math.abs(inTank(rig.tank()) - capacity) < 1e-3f, "the tank was not filled: " + inTank(rig.tank()) + " of " + capacity);
            helper.assertTrue(!rig.fabricator().cancelIntoOutput(0) && rig.fabricator().jobs().size() == 1 && body(rig.player()) == 20f,
                    "a cancel with no room in any tank: jobs " + rig.fabricator().jobs().size() + ", the bystander's reserve " + body(rig.player()) + " (want 20)");
            // Room again: the tank has it back, and the player's reserve is still their own.
            rig.tank().dustSource().take(Map.of(DustKinds.METALLIC, 5f), false);
            helper.assertTrue(rig.fabricator().cancelIntoOutput(0) && rig.fabricator().jobs().isEmpty(), "the cancel was still refused with room in the tank");
            helper.assertTrue(Math.abs(inTank(rig.tank()) - capacity) < 1e-3f && body(rig.player()) == 20f,
                    "the tank has its 5 back and the player nothing: tank " + inTank(rig.tank()) + " of " + capacity + ", player " + body(rig.player()) + " (want 20)");
        });
    }

    /**
     * A broken Fabricator gives each payer their share of a computer's job back, as dust never drops: the tank what it paid, a player
     * who is online their share at once, and one who has logged out theirs at their next login (the overworld's ledger).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void aBrokenFabricatorGivesEachPayerTheirShareBack(GameTestHelper helper) {
        scene(helper, new BlockPos(606_800, 80, 0), 0f, 18f, rig -> {
            var server = rig.level().getServer();
            UUID away = UUID.randomUUID();
            // A job as a save holds it: 8 Metallic paid, 2 by this player's reserve and 1 by another's, who has since logged out; the tank paid the other 5.
            FabricatorJob job = new FabricatorJob(ResourceLocation.withDefaultNamespace("stick"), List.of(new ItemStack(Items.STICK, 4)), List.of(), Optional.empty(),
                    DustCost.of(8, 0, 0, 0), 0, 40, List.of(), Map.of(rig.player().getUUID(), DustCost.of(2, 0, 0, 0), away, DustCost.of(1, 0, 0, 0)));
            plant(rig.level(), rig.fabricator(), saved(rig.level(), job));
            helper.assertTrue(rig.fabricator().jobs().size() == 1 && rig.fabricator().jobs().get(0).fromPlayers().size() == 2,
                    "the job's note of who paid what did not survive a save: " + rig.fabricator().jobs());
            rig.level().removeBlock(rig.pos(), false);
            helper.assertTrue(inTank(rig.tank()) == 5f && body(rig.player()) == 20f,
                    "after the break: tank " + inTank(rig.tank()) + " (want 5), the player at hand " + body(rig.player()) + " (want 20)");
            helper.assertTrue(DustOwed.of(server, away).get(DustKinds.METALLIC) == 1f, "the absent payer is owed " + DustOwed.of(server, away).amounts() + " (want 1 Metallic)");
            ServerPlayer back = TestPlayers.joinAs(helper, away);
            float got = body(back);
            boolean cleared = DustOwed.of(server, away).isFree();
            TestPlayers.remove(back);
            helper.assertTrue(cleared && got >= 1f - 1e-3f, "at login: Metallic " + got + " (want at least 1), ledger cleared " + cleared);
        });
    }

    /**
     * A job whose result can't be read back (its mod gone) gives back what it took, and its dust to whoever paid it: each player their
     * own share, the tank the rest. Nobody needs to be in reach for that, so the range stays at the suite's 0.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void aJobWhoseResultCannotBeReadGivesItsDustBackToWhoPaidIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(607_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            Rig rig = open(helper, pos, 0f, 18f);
            // One tick from done; 8 Metallic paid, 2 of them by this player's reserve and the rest by a tank.
            FabricatorJob job = new FabricatorJob(ResourceLocation.withDefaultNamespace("stick"), List.of(new ItemStack(Items.STICK, 4)), List.of(new ItemStack(Items.OAK_PLANKS, 2)),
                    Optional.empty(), DustCost.of(8, 0, 0, 0), 4, 5, List.of(), Map.of(rig.player().getUUID(), DustCost.of(2, 0, 0, 0)));
            CompoundTag tag = saved(rig.level(), job);
            ListTag makes = new ListTag();
            makes.add(goneItem("gone_mod:thing"));
            tag.put("results", makes);
            plant(rig.level(), rig.fabricator(), tag);
            helper.assertTrue(rig.fabricator().jobs().size() == 1 && rig.fabricator().jobs().get(0).results().isEmpty(), "the job should make what can't be read: " + rig.fabricator().jobs());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(rig.fabricator().jobs().isEmpty(), "the job is still in the queue"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(inTank(rig.tank()) == 6f && body(rig.player()) == 20f,
                                    "who paid gets it back: tank " + inTank(rig.tank()) + " (want 6), player " + body(rig.player()) + " (want 20)");
                        } finally {
                            rig.close();
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * A computer's tree is paid by the same sources and notes the same shares as a single craft: the tank, then the player, and a cancel
     * gives each their own back. Two chains are one run of the recipe.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void aComputersTreeNotesWhatAPlayerPaidToo(GameTestHelper helper) {
        scene(helper, new BlockPos(607_200, 80, 0), 3f, 20f, rig -> {
            helper.assertTrue(rig.fabricator().savePattern(DUSTY, 10), "the pattern was not saved");
            Fabricator.TreeOutcome outcome = StorageCrafting.queueTree(rig.level(), rig.fabricator(), ResourceLocation.withDefaultNamespace("chain"), 2);
            helper.assertTrue(outcome instanceof Fabricator.TreeOutcome.Queued && inTank(rig.tank()) == 0f && body(rig.player()) == 18f && rig.fabricator().jobs().size() == 1,
                    "the tree: " + outcome + ", tank " + inTank(rig.tank()) + ", player " + body(rig.player()));
            FabricatorJob job = rig.fabricator().jobs().get(0);
            helper.assertTrue(job.fromPlayers().size() == 1 && paidBy(job, rig.player()) == 2f, "the tree's job should note the 2 the player paid: " + shares(job));
            Config.FABRICATOR_BODY_DUST_RANGE.set(0);
            helper.assertTrue(rig.fabricator().cancelIntoOutput(0), "the cancel was refused");
            helper.assertTrue(inTank(rig.tank()) == 3f && body(rig.player()) == 20f,
                    "each payer's own share: tank " + inTank(rig.tank()) + " (want 3), player " + body(rig.player()) + " (want 20)");
        });
    }

    /**
     * The screen's cancel of a job nobody queued by hand is no way to take a tank's dust: with the tank full it is refused, and the player
     * who cancels has nothing added to their reserve; with room it goes through, the tank has what it paid and the player what they paid.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void theScreensCancelGivesEachPayerTheirOwnShareAndNeverATanksToWhoCancels(GameTestHelper helper) {
        scene(helper, new BlockPos(607_400, 80, 0), 3f, 20f, rig -> {
            Result paid = StorageCrafting.craft(rig.level(), rig.fabricator(), DUSTY, true);
            helper.assertTrue(paid == Result.QUEUED && inTank(rig.tank()) == 0f && body(rig.player()) == 18f,
                    "the tank and then the player pay: " + paid + ", tank " + inTank(rig.tank()) + ", player " + body(rig.player()));
            // The tank fills up meanwhile: no block has room for the 3 it paid.
            float capacity = DustTankBlockEntity.capacity();
            rig.tank().dustSource().give(Map.of(DustKinds.METALLIC, capacity), false);
            helper.assertTrue(!Fabricator.cancel(rig.player(), rig.fabricator(), 0) && rig.fabricator().jobs().size() == 1 && body(rig.player()) == 18f,
                    "the screen's cancel with no room in any tank: jobs " + rig.fabricator().jobs().size() + ", the canceller's reserve " + body(rig.player()) + " (want 18)");
            // Room again: the tank has its 3 back and the player their 2, and the canceller nothing more.
            rig.tank().dustSource().take(Map.of(DustKinds.METALLIC, 3f), false);
            helper.assertTrue(Fabricator.cancel(rig.player(), rig.fabricator(), 0) && rig.fabricator().jobs().isEmpty(), "the screen's cancel was refused with room in the tank");
            helper.assertTrue(Math.abs(inTank(rig.tank()) - capacity) < 1e-3f && body(rig.player()) == 20f,
                    "each payer's own share: tank " + inTank(rig.tank()) + " of " + capacity + ", player " + body(rig.player()) + " (want 20)");
        });
    }

    /**
     * A payment that is undone (an item vanished after the dust was taken) gives a player's reserve its dust back whole, even when the
     * reserve was over its capacity before it paid, as dust given back by a cancel or at login can leave it: {@code give} would refuse.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_body_dust")
    public static void aPaymentTakenBackGivesAPlayersReserveItsDustEvenOverCapacity(GameTestHelper helper) {
        scene(helper, new BlockPos(607_600, 80, 0), 0f, 0f, rig -> {
            float capacity = DustData.capacity(rig.player());
            rig.player().setData(ModAttachments.DUST, DustData.of(capacity + 10f, 0f, 0f, 0f));
            List<DustSource> sources = DustLinks.around(rig.level(), rig.pos());
            var paid = DustPay.pay(sources, DustCost.of(5, 0, 0, 0));
            helper.assertTrue(paid != null && Math.abs(body(rig.player()) - (capacity + 5f)) < 1e-3f, "the player pays 5: " + paid + ", reserve " + body(rig.player()) + " (want " + (capacity + 5f) + ")");
            DustPay.unpay(sources, paid);
            helper.assertTrue(Math.abs(body(rig.player()) - (capacity + 10f)) < 1e-3f, "the payment taken back: reserve " + body(rig.player()) + " (want " + (capacity + 10f) + ")");
        });
    }
}
