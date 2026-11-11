package com.voidreclaimer.compat.cc;

import com.voidreclaimer.api.event.FabricatorJobFinishedEvent;
import com.voidreclaimer.api.event.RailgunArrivedEvent;
import com.voidreclaimer.api.event.RailgunFiredEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/**
 * Turns our own events ({@code api.event}) into CC events on the computers listening to the block each one names
 * ({@link ListeningComputers}), so a script waits with {@code os.pullEvent} instead of asking over and over. On the game bus only while
 * CC: Tweaked is loaded. Every event's name starts {@code vr_}; its values are listed in {@code docs/CC_PERIPHERALS.md}.
 */
public final class CCEventBridge {
    /** A Fabricator finished a job: the recipe's id, then what went into its output as a list of {name, count}. */
    public static final String FABRICATOR_DONE = "vr_fabricator_done";

    /** A Cargo Railgun fired: its Catcher's x, y and z, then how many stacks went. */
    public static final String RAILGUN_FIRED = "vr_railgun_fired";
    /** A crate ended its flight to a Railgun Catcher: whether the Catcher caught it. */
    public static final String RAILGUN_ARRIVED = "vr_railgun_arrived";

    private CCEventBridge() {}

    @SubscribeEvent
    static void onFabricatorJobFinished(FabricatorJobFinishedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getFabricator(), FABRICATOR_DONE, event.getRecipe().toString(), items(event.getDelivered()));
    }

    /**
     * {@link RailgunFiredEvent} comes before the shot and can be cancelled, and nothing else can stop the shot after it. So this hears
     * it last, when every listener that came before has let it go (a cancelled event is not handed on).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRailgunFired(RailgunFiredEvent event) {
        BlockPos catcher = event.catcher();
        ListeningComputers.queue(event.level(), event.railgun(), RAILGUN_FIRED, catcher.getX(), catcher.getY(), catcher.getZ(), event.stacks());
    }

    /** To the Catcher the crate was sent to, caught or not: a crate that came down beside it or was knocked off course was not. */
    @SubscribeEvent
    static void onRailgunArrived(RailgunArrivedEvent event) {
        ListeningComputers.queue(event.level(), event.catcher(), RAILGUN_ARRIVED, event.caught());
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
