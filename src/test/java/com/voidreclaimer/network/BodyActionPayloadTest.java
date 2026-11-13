package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.ModuleKind;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BodyActionPayloadTest {
    private static BodyActionPayload roundTrip(BodyActionPayload payload) {
        ByteBuf buf = Unpooled.buffer();
        BodyActionPayload.STREAM_CODEC.encode(buf, payload);
        BodyActionPayload decoded = BodyActionPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        return decoded;
    }

    @Test
    void useToolCarriesTheSneakFlag() {
        assertTrue(roundTrip(BodyActionPayload.useTool(true, null)).sneak());
        assertFalse(roundTrip(BodyActionPayload.useTool(false, null)).sneak());
        assertEquals(BodyActionPayload.Action.USE_TOOL, roundTrip(BodyActionPayload.useTool(true, null)).action());
    }

    /** Click rewind: the face the client aimed at goes with the use, so a fast ship's block can be built against. */
    @Test
    void useToolCarriesTheClientsAim() {
        assertNull(roundTrip(BodyActionPayload.useTool(true, null)).aim());
        BlockHitResult aim = new BlockHitResult(new Vec3(20_000_123.25, 70.5, -19_999_877.75), Direction.WEST, new BlockPos(20_000_123, 70, -19_999_878), false);
        BlockHitResult back = roundTrip(BodyActionPayload.useTool(true, aim)).aim();
        assertNotNull(back);
        assertEquals(aim.getBlockPos(), back.getBlockPos());
        assertEquals(aim.getDirection(), back.getDirection());
        assertEquals(aim.getLocation(), back.getLocation());
        assertEquals(HitResult.Type.BLOCK, back.getType());
    }

    @Test
    void otherActionsRoundTrip() {
        BodyActionPayload payload = BodyActionPayload.installSection("hull", 7);
        assertEquals(payload, roundTrip(payload));
        BodyActionPayload select = BodyActionPayload.selectTool(2);
        assertEquals(select, roundTrip(select));
        assertEquals(ModuleKind.TOOL, roundTrip(select).kind());
    }
}
