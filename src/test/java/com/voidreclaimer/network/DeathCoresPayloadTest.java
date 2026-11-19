package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.core.BackupCoreList;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** {@link DeathCoresPayload}: a dead player's cores, charges and choice survive the wire (n1118g-death-charges). */
class DeathCoresPayloadTest {
    @Test
    void theCoresAndTheChoiceSurviveTheWire() {
        GlobalPos at = GlobalPos.of(Level.OVERWORLD, new BlockPos(40_001, 200, 40_000));
        var charged = new BackupCoreList.Entry(at, "Core 1", 3, Optional.of(new UUID(7L, 1L)));
        var empty = new BackupCoreList.Entry(GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 0)), "Core 2", 0);
        var payload = new DeathCoresPayload(new BackupCoreList(List.of(charged, empty), Optional.of(at)));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        DeathCoresPayload.STREAM_CODEC.encode(buf, payload);
        assertEquals(payload, DeathCoresPayload.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes(), "bytes left over");
    }
}
