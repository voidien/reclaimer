package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.NonWritableChannelException;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The channel a computer reads one file of a data core's disk through (CC track, item 5): the bytes from the start, seekable, never writable. */
class BytesChannelTest {
    private static SeekableByteChannel channel(String text) {
        return new BytesChannel(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void itReadsEveryByteAndThenMinusOne() throws IOException {
        SeekableByteChannel channel = channel("The Count\n");
        assertEquals(10, channel.size());
        ByteBuffer into = ByteBuffer.allocate(4);
        StringBuilder all = new StringBuilder();
        int read;
        while ((read = channel.read(into)) >= 0) {
            all.append(new String(into.array(), 0, read, StandardCharsets.UTF_8));
            into.clear();
        }
        assertEquals("The Count\n", all.toString());
        assertEquals(10, channel.position());
    }

    @Test
    void itSeeksAndReadsFromThere() throws IOException {
        SeekableByteChannel channel = channel("Data Core\n");
        channel.position(5);
        ByteBuffer into = ByteBuffer.allocate(16);
        assertEquals(5, channel.read(into));
        assertEquals("Core\n", new String(into.array(), 0, 5, StandardCharsets.UTF_8));
        channel.position(1_000);
        assertEquals(10, channel.position(), "a seek past the end stops at the end");
        assertEquals(-1, channel.read(ByteBuffer.allocate(1)));
        assertThrows(IllegalArgumentException.class, () -> channel.position(-1));
    }

    @Test
    void nothingCanBeWritten() throws IOException {
        SeekableByteChannel channel = channel("x");
        assertThrows(NonWritableChannelException.class, () -> channel.write(ByteBuffer.wrap(new byte[] {1})));
        assertThrows(NonWritableChannelException.class, () -> channel.truncate(0));
    }

    @Test
    void aClosedChannelCannotBeRead() throws IOException {
        SeekableByteChannel channel = channel("x");
        channel.close();
        assertFalse(channel.isOpen());
        assertThrows(IOException.class, () -> channel.read(ByteBuffer.allocate(1)));
    }
}
