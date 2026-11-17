package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** A picker row reaches the client as the server made it: its codec is written by hand, so a field out of order shows here. */
class ShellRowTest {
    private static final UUID ID = UUID.fromString("0a89fb70-437e-45d2-a200-39a999f09ad9");

    @Test
    void aRowComesBackWhole() {
        List<ShellRow> sent = List.of(
                new ShellRow(ID, 3, "void_reclaimer:deep_space", 126.5, ShellRow.READY, 0.8f),
                new ShellRow(ID, 4, "void_reclaimer:ruined_earth", -1, ShellRow.OUT_OF_RANGE, 0f, true, 0.45f),
                new ShellRow(ID, 5, "void_reclaimer:deep_space", 64, ShellRow.READY, 0.3f, true, ShellRow.NO_BATTERY));
        for (ShellRow row : sent) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            ShellRow.STREAM_CODEC.encode(buf, row);
            assertEquals(row, ShellRow.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        }
    }

    @Test
    void onlyADroneTheServerHasLoadedShowsItsBattery() {
        assertFalse(new ShellRow(ID, 1, "void_reclaimer:deep_space", 10, ShellRow.READY, 1f).showsBattery(), "a shell shows a battery");
        assertTrue(new ShellRow(ID, 2, "void_reclaimer:deep_space", 10, ShellRow.READY, 1f, true, 0f).showsBattery(), "an empty drone hides its battery");
        assertFalse(new ShellRow(ID, 3, "void_reclaimer:deep_space", 10, ShellRow.READY, 1f, true, ShellRow.NO_BATTERY).showsBattery(),
                "a drone the server hasn't loaded shows a battery");
    }
}
