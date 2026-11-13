package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.SystemKind;
import com.voidreclaimer.body.OnlineSystems.Entry;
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
        OnlineSystems log = OnlineSystems.EMPTY.after(DRONE, List.of(RELIC_SCANNER, DUST_SENSOR), 0L);
        assertEquals(List.of(new Entry(SystemKind.FRAME, DRONE), new Entry(SystemKind.SENSOR, RELIC_SCANNER), new Entry(SystemKind.SENSOR, DUST_SENSOR)),
                log.online());
    }

    @Test
    void onlyWhatIsNewGoesAtTheEndAndNothingNewChangesNothing() {
        OnlineSystems log = OnlineSystems.EMPTY.after(DRONE, List.of(DUST_SENSOR), 0L);
        assertSame(log, log.after(DRONE, List.of(DUST_SENSOR), 0L), "the same body again logs nothing");
        assertSame(log, log.after(DRONE, List.of(), 0L), "a sensor taken off stays logged");
        OnlineSystems more = log.after(MECH, List.of(DUST_SENSOR, RELIC_SCANNER), 0L);
        assertEquals(List.of(new Entry(SystemKind.FRAME, DRONE), new Entry(SystemKind.SENSOR, DUST_SENSOR), new Entry(SystemKind.FRAME, MECH),
                new Entry(SystemKind.SENSOR, RELIC_SCANNER)), more.online());
        assertSame(more, more.after(DRONE, List.of(RELIC_SCANNER), 0L), "back to a frame logged before: first time ever, not per session");
        assertTrue(more.has(SystemKind.FRAME, MECH));
        assertFalse(more.has(SystemKind.SENSOR, MECH), "a frame and a sensor with the same id are two systems");
    }

    @Test
    void aBareIdIsOursAndAnIdNothingHasIsKept() {
        OnlineSystems log = read("{\"online\": [{\"kind\": \"frame\", \"id\": \"drone\"}, {\"kind\": \"sensor\", \"id\": \"some_pack:gone_sensor\"}]}");
        assertEquals(List.of(new Entry(SystemKind.FRAME, DRONE), new Entry(SystemKind.SENSOR, GONE)), log.online(),
                "a bare id is ours; a sensor no pack has any more is kept, in order");
        assertEquals(log, read(OnlineSystems.CODEC.encodeStart(JsonOps.INSTANCE, log).getOrThrow().toString()), "the save reads back");
    }

    @Test
    void anEntryThatCannotBeReadCostsOnlyItself() {
        OnlineSystems log = read("{\"online\": [{\"kind\": \"warp_drive\", \"id\": \"drone\"}, {\"kind\": \"sensor\", \"id\": \"dust_sensor\"}]}");
        assertEquals(List.of(new Entry(SystemKind.SENSOR, DUST_SENSOR)), log.online());
    }

    @Test
    void aNewSystemTakesTheTimeOfTheLookAndAnOldOneKeepsItsOwn() {
        OnlineSystems log = OnlineSystems.EMPTY.after(DRONE, List.of(DUST_SENSOR), 400L);
        assertEquals(List.of(new Entry(SystemKind.FRAME, DRONE, 400L), new Entry(SystemKind.SENSOR, DUST_SENSOR, 400L)), log.online());
        assertSame(log, log.after(DRONE, List.of(DUST_SENSOR), 900L), "a later look at the same body logs nothing again");
        OnlineSystems more = log.after(MECH, List.of(DUST_SENSOR), 900L);
        assertEquals(List.of(new Entry(SystemKind.FRAME, DRONE, 400L), new Entry(SystemKind.SENSOR, DUST_SENSOR, 400L), new Entry(SystemKind.FRAME, MECH, 900L)),
                more.online(), "only the new frame takes the later time");
        assertTrue(more.has(SystemKind.FRAME, DRONE), "the time is no part of which system it is");
        assertEquals(List.of(new Entry(SystemKind.FRAME, DRONE), new Entry(SystemKind.SENSOR, DUST_SENSOR), new Entry(SystemKind.FRAME, MECH)), more.untimed());
        assertEquals(List.of(new Entry(SystemKind.FRAME, DRONE, 400L), new Entry(SystemKind.FRAME, MECH, 900L)), more.without(DUST_SENSOR).online());
    }

    @Test
    void theTimeIsSavedAndAnOldSaveWithoutOneReadsAsUnknown() {
        OnlineSystems old = read("{\"online\": [{\"kind\": \"frame\", \"id\": \"drone\"}]}");
        assertEquals(Entry.UNKNOWN, old.online().get(0).time(), "a save from before times were kept");
        String untimed = OnlineSystems.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow().toString();
        assertFalse(untimed.contains("time"), "an unknown time is not written: " + untimed);
        OnlineSystems timed = old.after(DRONE, List.of(DUST_SENSOR), 123_456_789_012L);
        assertEquals(timed, read(OnlineSystems.CODEC.encodeStart(JsonOps.INSTANCE, timed).getOrThrow().toString()), "the times read back");
        assertEquals(123_456_789_012L, timed.online().get(1).time());
        assertEquals(Entry.UNKNOWN, read("{\"online\": [{\"kind\": \"frame\", \"id\": \"drone\", \"time\": -5}]}").online().get(0).time(),
                "a time before the world began reads as unknown");
        ByteBuf buf = Unpooled.buffer();
        OnlineSystems.STREAM_CODEC.encode(buf, timed);
        assertEquals(timed, OnlineSystems.STREAM_CODEC.decode(buf), "the synced copy carries the times");
    }

    /** {@link SystemKind} is saved by its name and synced by its order, so neither may change (it moved into the api on 2026-11-13, i189). */
    @Test
    void aSystemKindKeepsItsSavedNameAndItsPlaceOnTheWire() {
        assertEquals(List.of("frame", "sensor"), java.util.Arrays.stream(SystemKind.values()).map(SystemKind::getSerializedName).toList());
        assertEquals(List.of(new Entry(SystemKind.SENSOR, DUST_SENSOR)), read("{\"online\": [{\"kind\": \"sensor\", \"id\": \"dust_sensor\"}]}").online());
        ByteBuf buf = Unpooled.buffer();
        SystemKind.STREAM_CODEC.encode(buf, SystemKind.SENSOR);
        assertEquals(1, net.minecraft.network.codec.ByteBufCodecs.VAR_INT.decode(buf), "a sensor is sent as 1");
    }

    @Test
    void anOldSaveWithoutTheLogReadsAsEmpty() {
        assertEquals(OnlineSystems.EMPTY, read("{}"));
    }

    @Test
    void theSyncedCopyMatches() {
        OnlineSystems log = OnlineSystems.EMPTY.after(MECH, List.of(GONE, DUST_SENSOR), 0L);
        ByteBuf buf = Unpooled.buffer();
        OnlineSystems.STREAM_CODEC.encode(buf, log);
        assertEquals(log, OnlineSystems.STREAM_CODEC.decode(buf));
    }

    @Test
    void forgettingAnIdTakesItsEntriesAndKeepsTheOrderOfTheRest() {
        OnlineSystems log = OnlineSystems.EMPTY.after(DRONE, List.of(RELIC_SCANNER, DUST_SENSOR), 0L);
        assertEquals(List.of(new Entry(SystemKind.FRAME, DRONE), new Entry(SystemKind.SENSOR, DUST_SENSOR)), log.without(RELIC_SCANNER).online());
        assertSame(log, log.without(GONE));
        // What was forgotten is logged again by the next look, at the end, as the first time.
        assertEquals(List.of(new Entry(SystemKind.SENSOR, RELIC_SCANNER), new Entry(SystemKind.SENSOR, DUST_SENSOR), new Entry(SystemKind.FRAME, DRONE)),
                log.without(DRONE).after(DRONE, List.of(), 0L).online());
    }
}
