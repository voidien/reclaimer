package com.voidreclaimer.weather;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.event.SpaceWeatherEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * A Toxic Air Filter's work: it keeps the air off a body completely for as long as it has filters to burn. It burns only while the air
 * reaches the body, so a roof saves them, and the unused part of a filter stays with the body when it goes indoors.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class AirFilters {
    private AirFilters() {}

    @SubscribeEvent
    static void onExposed(SpaceWeatherEvent.Exposed event) {
        ServerPlayer player = event.getPlayer();
        ModuleStats.AirFilter filter = of(player, event.getId());
        if (filter == null) {
            return;
        }
        if (breathes(player, filter)) {
            event.setCanceled(true);
        } else {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.air_filter.empty"), true);
        }
    }

    /** A filter on a section that still works and stops {@code weather}, if the body has one. */
    @Nullable
    private static ModuleStats.AirFilter of(ServerPlayer player, ResourceLocation weather) {
        BodyData body = Bodies.data(player);
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && module.airFilter().filter(filter -> filter.weather().contains(weather)).isPresent()
                    && Wear.efficiency(Wear.condition(body.section(entry.getKey().socket()))) > 0f) {
                return module.airFilter().get();
            }
        }
        return null;
    }

    /** One second of clean air: what is left of the last filter, or a new one from the inventory. False when there are none. */
    private static boolean breathes(ServerPlayer player, ModuleStats.AirFilter filter) {
        int left = player.getData(ModAttachments.AIR_FILTER_SECONDS);
        if (left > 0) {
            player.setData(ModAttachments.AIR_FILTER_SECONDS, left - 1);
            return true;
        }
        List<ItemStack> items = player.getInventory().items;
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack stack = items.get(slot);
            if (stack.is(ModTags.AIR_FILTERS) && !InventoryLock.isLocked(player, slot)) {
                stack.shrink(1);
                player.setData(ModAttachments.AIR_FILTER_SECONDS, filter.secondsPerItem() - 1);
                return true;
            }
        }
        return false;
    }
}
