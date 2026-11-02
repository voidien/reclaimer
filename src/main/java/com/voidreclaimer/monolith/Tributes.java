package com.voidreclaimer.monolith;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.VillageTributeEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * What a village leaves at its Monolith, once a Minecraft day. A wary village gives little, a trusting one more, and only a village that trusts you
 * gives up Void Alloy. What it gives is in loot tables, so a pack can change it. A village nobody has seen for a while catches up, up to a point.
 */
public final class Tributes {
    /** Food and farm goods, rolled once for each share of a tribute. */
    public static final ResourceKey<LootTable> VILLAGE = ResourceKey.create(Registries.LOOT_TABLE, VoidReclaimer.id("tribute/village"));
    /** Rolled once a tribute, for a village that trusts you enough. */
    public static final ResourceKey<LootTable> TRUSTED = ResourceKey.create(Registries.LOOT_TABLE, VoidReclaimer.id("tribute/trusted"));
    /** The most days a village owes: slots hold only so much, and a long absence shouldn't flood them. */
    private static final int MOST_DAYS = 7;

    private Tributes() {}

    /** One look at {@code monolith}'s village at game time {@code now}. */
    public static void tick(ServerLevel level, MonolithBlockEntity monolith, long now) {
        Village village = monolith.village();
        long day = Config.MONOLITH_TRIBUTE_TICKS.get();
        if (village.finished() == 0 || now < village.nextTributeAt()) {
            return;
        }
        long late = now - village.nextTributeAt();
        long owed = late / day + 1L;
        for (long i = 0L; i < Math.min(owed, MOST_DAYS); i++) {
            give(level, monolith);
        }
        monolith.setVillage(monolith.village().tributeAt(village.nextTributeAt() + owed * day));
    }

    private static void give(ServerLevel level, MonolithBlockEntity monolith) {
        List<ItemStack> items = roll(level, monolith.trust());
        if (NeoForge.EVENT_BUS.post(new VillageTributeEvent(level, monolith.getBlockPos(), monolith.trust(), items)).isCanceled()) {
            return;
        }
        ItemStackHandler slots = monolith.tributes();
        for (ItemStack item : items) {
            // Full slots mean a tribute nobody came for: what doesn't fit stays in the village.
            ItemHandlerHelper.insertItem(slots, item, false);
        }
    }

    /** What a village at {@code trust} gives today. */
    public static List<ItemStack> roll(ServerLevel level, int trust) {
        LootParams params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
        LootTable food = level.getServer().reloadableRegistries().getLootTable(VILLAGE);
        List<ItemStack> items = new ArrayList<>();
        int shares = Trust.scale(trust, Config.MONOLITH_TRIBUTE_FEWEST.get(), Config.MONOLITH_TRIBUTE_MOST.get());
        for (int share = 0; share < shares; share++) {
            items.addAll(food.getRandomItems(params));
        }
        if (trust >= Config.MONOLITH_ALLOY_TRUST.get()) {
            items.addAll(level.getServer().reloadableRegistries().getLootTable(TRUSTED).getRandomItems(params));
        }
        return items;
    }
}
