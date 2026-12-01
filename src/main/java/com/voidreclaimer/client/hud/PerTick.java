package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.function.Supplier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Something the HUD works out at most once a client tick, for the frames until the next tick to share: what it shows only changes on a
 * tick, so nothing is rebuilt every frame (docs/design/ui.md, "HUD"). It is worked out afresh on the next tick, and sooner when what it was
 * worked out for changes: a key compared by identity (the body, which is a new entity in a new level) and a number (the room it has).
 * The value may be null. Used on the render thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class PerTick<T> {
    /** Client ticks so far, the paused ones too. */
    private static long ticks;

    private boolean made;
    private long madeAt;
    private Object madeFor;
    private int madeWith;
    private T value;

    /** The value for {@code key} this tick, from {@code make} the first time it is asked for. */
    public T get(Object key, Supplier<T> make) {
        return get(ticks, key, 0, make);
    }

    /** The value for {@code key} and {@code number} this tick, from {@code make} the first time it is asked for. */
    public T get(Object key, int number, Supplier<T> make) {
        return get(ticks, key, number, make);
    }

    T get(long tick, Object key, int number, Supplier<T> make) {
        if (!made || tick != madeAt || key != madeFor || number != madeWith) {
            value = make.get();
            madeAt = tick;
            madeFor = key;
            madeWith = number;
            made = true;
        }
        return value;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Pre event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.PER_TICK_TICK_START, started);
    }

    private static void clientTick(ClientTickEvent.Pre event) {
        ticks++;
    }
}
