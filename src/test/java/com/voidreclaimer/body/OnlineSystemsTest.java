package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.body.OnlineSystems.Entry;
import com.voidreclaimer.body.OnlineSystems.Kind;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The systems that have come online, first time ever, as logged, saved and synced (docs/design/ui.md, "Systems online"). Ids only, for {@code fastTest}. */
class OnlineSystemsTest {
    private static final ResourceLocation DRONE = id("void_reclaimer", "drone");
    private static final ResourceLocation MECH = id("void_reclaimer", "mech");
    private static final ResourceLocation DUST_SENSOR = id("void_reclaimer", "dust_sensor");
    private static final ResourceLocation RELIC_SCANNER = id("void_reclaimer", "relic_scanner");
    private static final ResourceLocation GONE = id("some_pack", "gone_sensor");

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    private static OnlineSystems read(String json) {
        return OnlineSystems.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void theFirstLookLogsTheFrameThenItsSensorsInOrder() {
        OnlineSystems log = OnlineSystems.EMPTY.after(DRONE, List.of(RELIC_SCANNER, DUST_SENSOR));
        assertEquals(List.of(new Entry(Kind.FRAME, DRONE), new Entry(Kind.SENSOR, RELIC_SCANNER), new Entry(Kind.SENSOR, DUST_SENSOR)),
                log.online());
    }

    @Test
    void onlyWhatIsNewGoesAtTheEndAndNothingNewChangesNothing() {
        OnlineSystems log = OnlineSystems.EMPTY.after(DRONE, List.of(DUST_SENSOR));
        assertSame(log, log.after(DRONE, List.of(DUST_SENSOR)), "the same body again logs nothing");
        assertSame(log, log.after(DRONE, List.of()), "a sensor taken off stays logged");
        OnlineSystems more = log.after(MECH, List.of(DUST_SENSOR, RELIC_SCANNER));
        assertEquals(List.of(new Entry(Kind.FRAME, DRONE), new Entry(Kind.SENSOR, DUST_SENSOR), new Entry(Kind.FRAME, MECH),
                new Entry(Kind.SENSOR, RELIC_SCANNER)), more.online());
        assertSame(more, more.after(DRONE, List.of(RELIC_SCANNER)), "back to a frame logged before: first time ever, not per session");
        assertTrue(more.has(Kind.FRAME, MECH));
        assertFalse(more.has(Kind.SENSOR, MECH), "a frame and a sensor with the same id are two systems");
    }

    @Test
    void aBareIdIsOursAndAnIdNothingHasIsKept() {
        OnlineSystems log = read("{\"online\": [{\"kind\": \"frame\", \"id\": \"drone\"}, {\"kind\": \"sensor\", \"id\": \"some_pack:gone_sensor\"}]}");
        assertEquals(List.of(new Entry(Kind.FRAME, DRONE), new Entry(Kind.SENSOR, GONE)), log.online(),
                "a bare id is ours; a sensor no pack has any more is kept, in order");
        assertEquals(log, read(OnlineSystems.CODEC.encodeStart(JsonOps.INSTANCE, log).getOrThrow().toString()), "the save reads back");
    }

    @Test
    void anEntryThatCannotBeReadCostsOnlyItself() {
        OnlineSystems log = read("{\"online\": [{\"kind\": \"warp_drive\", \"id\": \"drone\"}, {\"kind\": \"sensor\", \"id\": \"dust_sensor\"}]}");
        assertEquals(List.of(new Entry(Kind.SENSOR, DUST_SENSOR)), log.online());
    }

    @Test
    void anOldSaveWithoutTheLogReadsAsEmpty() {
        assertEquals(OnlineSystems.EMPTY, read("{}"));
    }

    @Test
    void theSyncedCopyMatches() {
        OnlineSystems log = OnlineSystems.EMPTY.after(MECH, List.of(GONE, DUST_SENSOR));
        ByteBuf buf = Unpooled.buffer();
        OnlineSystems.STREAM_CODEC.encode(buf, log);
        assertEquals(log, OnlineSystems.STREAM_CODEC.decode(buf));
    }

    @Test
    void forgettingAnIdTakesItsEntriesAndKeepsTheOrderOfTheRest() {
        OnlineSystems log = OnlineSystems.EMPTY.after(DRONE, List.of(RELIC_SCANNER, DUST_SENSOR));
        assertEquals(List.of(new Entry(Kind.FRAME, DRONE), new Entry(Kind.SENSOR, DUST_SENSOR)), log.without(RELIC_SCANNER).online());
        assertSame(log, log.without(GONE));
        // What was forgotten is logged again by the next look, at the end, as the first time.
        assertEquals(List.of(new Entry(Kind.SENSOR, RELIC_SCANNER), new Entry(Kind.SENSOR, DUST_SENSOR), new Entry(Kind.FRAME, DRONE)),
                log.without(DRONE).after(DRONE, List.of()).online());
    }
}
