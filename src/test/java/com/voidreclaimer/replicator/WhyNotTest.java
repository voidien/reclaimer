package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class WhyNotTest {
    private static final ResourceLocation METALLIC = VoidReclaimer.id("metallic");
    private static final ResourceLocation SILICATE = VoidReclaimer.id("silicate");
    private static final List<ResourceLocation> KINDS = List.of(METALLIC, SILICATE);
    private static final DustCost COST = new DustCost(Map.of(METALLIC, 950f, SILICATE, 20f));

    private static Optional<Component> why(boolean queueFull, DustCost cost, DustData dust, float capacity, List<WhyNot.ItemShort> items) {
        return WhyNot.of(queueFull, cost, KINDS, dust, capacity, kind -> Component.literal(kind.getPath()), items);
    }

    private static String key(Optional<Component> why) {
        return ((TranslatableContents) why.orElseThrow().getContents()).getKey();
    }

    private static Object[] args(Optional<Component> why) {
        Object[] args = ((TranslatableContents) why.orElseThrow().getContents()).getArgs();
        Object[] plain = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            plain[i] = args[i] instanceof Component component ? component.getString() : args[i];
        }
        return plain;
    }

    private static DustData dust(float metallic, float silicate) {
        return DustData.EMPTY.with(METALLIC, metallic).with(SILICATE, silicate);
    }

    @Test
    void aPriceBiggerThanTheBodyHoldsSaysHowMuchRoomItNeeds() {
        var why = why(false, COST, dust(200f, 0f), 200f, List.of());
        assertEquals("replicator.void_reclaimer.why.storage", key(why));
        assertArrayEquals(new Object[] {950, "metallic", 200}, args(why), "room before dust: no amount of gathering pays it");
    }

    @Test
    void dustShortSaysHowMuchMoreOfWhichKind() {
        var why = why(false, COST, dust(120f, 20f), 1000f, List.of());
        assertEquals("replicator.void_reclaimer.why.dust", key(why));
        assertArrayEquals(new Object[] {830, "metallic"}, args(why));
        assertArrayEquals(new Object[] {5, "silicate"}, args(why(false, COST, dust(950f, 15f), 1000f, List.of())));
    }

    @Test
    void everyKindThatIsShortIsNamedInOneLineInThePricesOrder() {
        var why = why(false, COST, dust(120f, 15f), 1000f, List.of());
        assertEquals("replicator.void_reclaimer.why.dusts", key(why), "two kinds short: one line names both");
        assertEquals(List.of(new WhyNot.DustShort(METALLIC, 830), new WhyNot.DustShort(SILICATE, 5)), WhyNot.shortOf(COST, KINDS, dust(120f, 15f)));
        Component list = (Component) ((TranslatableContents) why.orElseThrow().getContents()).getArgs()[0];
        List<Object[]> parts = list.getSiblings().stream().filter(part -> part.getContents() instanceof TranslatableContents)
                .map(part -> args(Optional.of(part))).toList();
        assertEquals(2, parts.size(), "a part for each kind short");
        assertArrayEquals(new Object[] {830, "metallic"}, parts.get(0));
        assertArrayEquals(new Object[] {5, "silicate"}, parts.get(1));
        assertEquals(List.of(new WhyNot.DustShort(SILICATE, 5)), WhyNot.shortOf(COST, KINDS, dust(950f, 15.5f)), "a kind that is paid is left out, and the want is rounded up");
        assertTrue(WhyNot.shortOf(COST, KINDS, dust(949.99995f, 20f)).isEmpty(), "a hair under the price pays it");
    }

    @Test
    void anItemShortComesAfterTheDust() {
        List<WhyNot.ItemShort> items = List.of(new WhyNot.ItemShort(Component.literal("iron ingot"), 0), new WhyNot.ItemShort(Component.literal("gear"), 2));
        assertEquals("replicator.void_reclaimer.why.dusts", key(why(false, COST, dust(0f, 0f), 1000f, items)));
        var why = why(false, COST, dust(950f, 20f), 1000f, items);
        assertEquals("replicator.void_reclaimer.why.items", key(why));
        assertArrayEquals(new Object[] {2, "gear"}, args(why));
    }

    @Test
    void aFullQueueComesFirst() {
        assertEquals("replicator.void_reclaimer.why.queue_full", key(why(true, COST, dust(0f, 0f), 200f, List.of())));
    }

    @Test
    void nothingToSayWhenItCanBeQueued() {
        assertTrue(why(false, COST, dust(950f, 20f), 1000f, List.of()).isEmpty());
        assertTrue(why(false, COST, dust(949.99995f, 20f), 950f, List.of()).isEmpty(), "a hair under the price pays it, as canAfford has it");
    }
}
