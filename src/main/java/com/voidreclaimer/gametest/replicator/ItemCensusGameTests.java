package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.debug.ItemCensus;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorJob;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The item census counts what a body and the Replicator keep that can't be read (an item's mod gone), by id (i143, i147). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class ItemCensusGameTests {
    /**
     * A body keeps a gone section, a gone module and a gone item waiting to be handed back; the Replicator keeps a job's gone item, a whole job that
     * can't be read (its items) and a gone output item. The census names each by id, and counts what a job makes (not counted for a readable job
     * either) nowhere.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theCensusCountsWhatAGoneModLeavesUnread(GameTestHelper helper) {
        var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 267_000.5, 80, 0.5);
        try {
            CompoundTag savedBody = (CompoundTag) BodyData.CODEC.encodeStart(ops, Bodies.starter()).getOrThrow();
            ListTag sections = savedBody.getList("sections", Tag.TAG_COMPOUND);
            ListTag modules = savedBody.getList("modules", Tag.TAG_COMPOUND);
            CompoundTag goneSection = sections.getCompound(0).copy();
            goneSection.put("item", gone("gone_mod:part"));
            sections.add(goneSection);
            CompoundTag goneModule = modules.getCompound(0).copy();
            goneModule.put("mount", BodyData.Mount.CODEC.encodeStart(ops, new BodyData.Mount("rotor_front_right", ModuleKind.THRUSTER, 0)).getOrThrow());
            goneModule.put("item", gone("gone_mod:part"));
            modules.add(goneModule);
            ListTag pending = new ListTag();
            pending.add(gone("gone_mod:part"));
            savedBody.put("pending", pending);
            BodyData body = BodyData.CODEC.parse(ops, savedBody).getOrThrow();
            helper.assertTrue(body.unread().sections().size() == 1 && body.unread().modules().size() == 1 && body.unread().pending().size() == 1, "the body kept " + body.unread());
            Bodies.store(player, body);

            ReplicatorJob job = new ReplicatorJob(VoidReclaimer.id("replicator/scaffold"), List.of(new ItemStack(Items.IRON_INGOT)), DustCost.of(4, 0, 0, 0),
                    List.of(new ItemStack(Items.COBBLESTONE, 2)), Optional.empty(), 0, 2);
            ReplicatorData plain = ReplicatorData.EMPTY.withJobs(List.of(job)).withBuffer(List.of(new ItemStack(Items.STICK)));
            CompoundTag savedReplicator = (CompoundTag) ReplicatorData.CODEC.encodeStart(ops, plain).getOrThrow();
            ListTag jobs = savedReplicator.getList("jobs", Tag.TAG_COMPOUND);
            CompoundTag jobTag = jobs.getCompound(0);
            jobTag.getList("items", Tag.TAG_COMPOUND).add(gone("gone_mod:paid"));
            jobTag.getList("results", Tag.TAG_COMPOUND).add(gone("gone_mod:made"));
            CompoundTag badJob = jobTag.copy();
            badJob.putString("recipe", "Not An Id!");
            jobs.add(badJob);
            savedReplicator.getList("buffer", Tag.TAG_COMPOUND).add(gone("gone_mod:output"));
            ReplicatorData data = ReplicatorData.CODEC.parse(ops, savedReplicator).getOrThrow();
            helper.assertTrue(data.jobs().size() == 1 && data.unreadJobs().size() == 1 && data.unreadItems().size() == 1, "the Replicator kept " + data.unreadJobs() + ", " + data.unreadItems());
            Replicator.store(player, data);

            Map<String, Integer> counts = ItemCensus.of(player).counts();
            helper.assertTrue(counts.getOrDefault("unread gone_mod:part", 0) == 3, "a gone section, module and waiting item are three: " + counts);
            helper.assertTrue(counts.getOrDefault("unread gone_mod:paid", 0) == 2, "what a job and a job that can't be read both took, two: " + counts);
            helper.assertTrue(counts.getOrDefault("unread minecraft:cobblestone", 0) == 2, "a job that can't be read as a whole holds its readable items unread too: " + counts);
            helper.assertTrue(counts.getOrDefault("unread gone_mod:output", 0) == 1, "an output item that can't be read is one: " + counts);
            helper.assertTrue(!counts.containsKey("unread gone_mod:made"), "what a job makes is not counted, as it is not for a readable job: " + counts);
            helper.assertTrue(counts.getOrDefault("minecraft:cobblestone", 0) == 2 && counts.getOrDefault("minecraft:stick", 0) == 1, "the readable items are counted as before: " + counts);
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /** A saved item of a mod that is gone: its id names no item. */
    private static CompoundTag gone(String id) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        item.putInt("count", 1);
        return item;
    }
}
