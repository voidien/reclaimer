package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.ServerConfigPayload;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ConfigSyncTest {
    @Test
    void theOwnerOfTheWorldIsNotSentItsOwnFile() {
        assertFalse(ConfigSync.sendsTo(true));
        assertTrue(ConfigSync.sendsTo(false));
    }

    @Test
    void theServersFileReachesThePlayerByteForByte() {
        byte[] toml = "[flight]\nthrust = 0.25\n# a comment, ü\n".getBytes(StandardCharsets.UTF_8);
        ByteBuf buf = Unpooled.buffer();
        ServerConfigPayload.STREAM_CODEC.encode(buf, new ServerConfigPayload(toml));
        assertArrayEquals(toml, ServerConfigPayload.STREAM_CODEC.decode(buf).toml());
    }

    @Test
    void theWholeDefaultConfigFitsInOnePayload() throws IOException {
        // config_defaults.txt lists every option once (ConfigStaleTest); a real file adds a comment line or two each, so allow ten times.
        try (InputStream in = ConfigSyncTest.class.getResourceAsStream("/config_defaults.txt")) {
            assertTrue(in != null, "config_defaults.txt is missing");
            int size = in.readAllBytes().length;
            assertTrue(size * 10 < ServerConfigPayload.MOST_BYTES, "the default config list is " + size + " bytes");
        }
    }
}
