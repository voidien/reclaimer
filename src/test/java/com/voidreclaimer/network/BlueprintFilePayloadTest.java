package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.EncoderException;
import org.junit.jupiter.api.Test;

class BlueprintFilePayloadTest {
    @Test
    void theAskCarriesTheOwnerAndFile() {
        ByteBuf buf = Unpooled.buffer();
        BlueprintFilePayload.STREAM_CODEC.encode(buf, new BlueprintFilePayload("Dev", "my vessel.nbt"));
        BlueprintFilePayload decoded = BlueprintFilePayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        assertEquals(new BlueprintFilePayload("Dev", "my vessel.nbt"), decoded);
    }

    @Test
    void theFileComesWhole() {
        byte[] bytes = new byte[BlueprintFilePayload.Data.MAX_BYTES];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (i * 31);
        }
        ByteBuf buf = Unpooled.buffer();
        BlueprintFilePayload.Data.STREAM_CODEC.encode(buf, new BlueprintFilePayload.Data("Dev", "ship.nbt", bytes));
        BlueprintFilePayload.Data decoded = BlueprintFilePayload.Data.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        assertEquals("Dev", decoded.owner());
        assertEquals("ship.nbt", decoded.file());
        assertArrayEquals(bytes, decoded.bytes());
        // It fits a packet's megabyte with its names.
        assertTrue(BlueprintFilePayload.Data.MAX_BYTES + 3 * (3 + BlueprintFilePayload.MAX_NAME * 3) < 1_048_576);
    }

    @Test
    void aRefusalIsEmpty() {
        assertEquals(0, BlueprintFilePayload.Data.refused("Dev", "ship.nbt").bytes().length);
    }

    @Test
    void aFileTooBigIsNotSent() {
        ByteBuf buf = Unpooled.buffer();
        BlueprintFilePayload.Data tooBig = new BlueprintFilePayload.Data("Dev", "ship.nbt", new byte[BlueprintFilePayload.Data.MAX_BYTES + 1]);
        assertThrows(EncoderException.class, () -> BlueprintFilePayload.Data.STREAM_CODEC.encode(buf, tooBig));
    }
}
