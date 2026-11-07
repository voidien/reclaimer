package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** A first sync (joining, coming back, changing dimension) toasts nothing, even over an empty default the client made early; a later one toasts what is new. */
class ReplicatorSyncTest {
    private static final ReplicatorData REACHED = ReplicatorData.EMPTY.withUnlocked(Milestones.AWAKENING);

    private record Call(@Nullable ReplicatorData previous, ReplicatorData current) {}

    private static List<Call> sync(boolean initialSync, @Nullable ReplicatorData previous, ReplicatorData sent) {
        List<Call> calls = new ArrayList<>();
        BiConsumer<ReplicatorData, ReplicatorData> old = ReplicatorData.clientSyncListener;
        ReplicatorData.clientSyncListener = (p, c) -> calls.add(new Call(p, c));
        try {
            ReplicatorSync handler = new ReplicatorSync();
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            handler.write(buf, sent, initialSync);
            ReplicatorData back = handler.read(null, buf, previous);
            assertEquals(0, buf.readableBytes(), "bytes left over");
            assertEquals(sent, back);
        } finally {
            ReplicatorData.clientSyncListener = old;
        }
        return calls;
    }

    @Test
    void aFirstSyncOverAnEarlyEmptyDefaultToastsNothing() {
        List<Call> calls = sync(true, ReplicatorData.EMPTY, REACHED);
        assertEquals(1, calls.size());
        assertNull(calls.get(0).previous(), "a first sync tells the client nothing changed");
        assertEquals(List.of(), ReplicatorData.newlyUnlocked(calls.get(0).previous(), calls.get(0).current()));
    }

    @Test
    void aLaterSyncToastsWhatIsNew() {
        List<Call> calls = sync(false, ReplicatorData.EMPTY, REACHED);
        assertEquals(1, calls.size());
        assertSame(ReplicatorData.EMPTY, calls.get(0).previous());
        assertEquals(List.of(Milestones.AWAKENING), ReplicatorData.newlyUnlocked(calls.get(0).previous(), calls.get(0).current()));
    }
}
