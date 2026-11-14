package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.replicator.DustCost;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What a Fabricator job saves of who paid its dust ({@code from_players}), and that a save from before it still reads. */
class FabricatorJobTest {
    private static final UUID ANA = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final ResourceLocation STICK = ResourceLocation.fromNamespaceAndPath("minecraft", "stick");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static FabricatorJob job(Map<UUID, DustCost> fromPlayers) {
        return new FabricatorJob(STICK, List.of(), List.of(), Optional.empty(), DustCost.of(5, 0, 0, 0), 0, 40, List.of(), fromPlayers);
    }

    @Test
    void aJobKeepsWhatEachPlayerPaidOfItsDust() {
        FabricatorJob job = job(Map.of(ANA, DustCost.of(2, 0, 0, 0)));
        Tag saved = FabricatorJob.CODEC.encodeStart(NbtOps.INSTANCE, job).getOrThrow();
        assertEquals(2f, ((CompoundTag) saved).getCompound("from_players").getCompound(ANA.toString()).getFloat("void_reclaimer:metallic"),
                "written as a map of the player's id to what they paid");
        FabricatorJob read = FabricatorJob.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(job, read);
        assertEquals(2f, read.fromPlayers().get(ANA).get(DustKinds.METALLIC));
    }

    @Test
    void aJobNoPlayerPaidForWritesNothingExtra() {
        Tag saved = FabricatorJob.CODEC.encodeStart(NbtOps.INSTANCE, job(Map.of())).getOrThrow();
        assertFalse(((CompoundTag) saved).contains("from_players"), "so every save from before reads and writes the same");
    }

    @Test
    void aJobSavedBeforePlayersPaidReadsAsPaidByTheBlocks() {
        var old = JsonParser.parseString("{\"recipe\": \"minecraft:stick\", \"dust\": {\"void_reclaimer:metallic\": 5.0}, \"total\": 40}");
        FabricatorJob read = FabricatorJob.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertTrue(read.fromPlayers().isEmpty());
        assertEquals(5f, read.dust().get(DustKinds.METALLIC));
    }

    @Test
    void theClientIsNotSentWhoPaid() {
        FabricatorJob job = job(Map.of(ANA, DustCost.of(2, 0, 0, 0)));
        FabricatorJob shown = job.withoutUnread();
        assertTrue(shown.fromPlayers().isEmpty(), "the queue is shown, and keeps nothing");
        assertEquals(job.dust(), shown.dust());
        assertEquals(job.total(), shown.total());
        FabricatorJob plain = job(Map.of());
        assertSame(plain, plain.withoutUnread(), "a job with nothing to leave out is sent as it is");
    }

    @Test
    void aJobKeepsWhoPaidAsItWorks() {
        FabricatorJob job = job(Map.of(ANA, DustCost.of(2, 0, 0, 0)));
        assertEquals(job.fromPlayers(), job.advanced(3).fromPlayers());
        assertEquals(3, job.advanced(3).progress());
    }
}
