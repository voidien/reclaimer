package com.voidreclaimer.compat.cc;

import com.voidreclaimer.api.event.FabricatorJobFinishedEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;

/**
 * Turns our own events ({@code api.event}) into CC events on the computers listening to the block each one names
 * ({@link ListeningComputers}), so a script waits with {@code os.pullEvent} instead of asking over and over. On the game bus only while
 * CC: Tweaked is loaded. Every event's name starts {@code vr_}; its values are listed in {@code docs/CC_PERIPHERALS.md}.
 */
public final class CCEventBridge {
    /** A Fabricator finished a job: the recipe's id, then what went into its output as a list of {name, count}. */
    public static final String FABRICATOR_DONE = "vr_fabricator_done";

    private CCEventBridge() {}

    @SubscribeEvent
    static void onFabricatorJobFinished(FabricatorJobFinishedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getFabricator(), FABRICATOR_DONE, event.getRecipe().toString(), items(event.getDelivered()));
    }

    private static List<Map<String, Object>> items(List<ItemStack> stacks) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                items.add(LuaValues.item(stack));
            }
        }
        return items;
    }
}
