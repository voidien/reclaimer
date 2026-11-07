package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The portal links reach the clients on Earth whole, for the way-home marker (UI 6.4c). */
class PortalLinksSyncTest {
    private static PortalLinks roundTrip(PortalLinks links) {
        var buf = Unpooled.buffer();
        PortalLinks.STREAM_CODEC.encode(buf, links);
        PortalLinks back = PortalLinks.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        return back;
    }

    @Test
    void nothingYetSyncsAsNothing() {
        assertEquals(PortalLinks.NONE, roundTrip(PortalLinks.NONE));
    }

    @Test
    void theGateAndTheExitSyncWhole() {
        var dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "deep_space"));
        PortalLinks links = PortalLinks.NONE
                .withGate(new PortalLinks.Gate(new BlockPos(-40, 72, 17), 12, 6))
                .withExit(new PortalLinks.Exit(dimension, new Vec3(1.5, 80.25, -3.75), Direction.WEST));
        assertEquals(links, roundTrip(links));
        PortalLinks gateOnly = PortalLinks.NONE.withGate(new PortalLinks.Gate(new BlockPos(-40, 72, 17), 12, 6));
        assertEquals(Optional.empty(), roundTrip(gateOnly).exit());
    }
}
