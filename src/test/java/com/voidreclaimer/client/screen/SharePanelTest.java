package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.network.StationSharesPayload.Named;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SharePanelTest {
    private static final Named ME = named("Me"), BUILDER = named("Builder"), ANN = named("ann"), BOB = named("Bob"), GONE = named("Gone");

    private static Named named(String name) {
        return new Named(UUID.nameUUIDFromBytes(name.getBytes()), name);
    }

    @Test
    void onlinePlayersComeByNameThenTheOfflineOnesOnTheList() {
        List<SharePanel.Row> rows = SharePanel.rows(List.of(BOB, ME, BUILDER, ANN), ME.id(), Optional.of(BUILDER.id()), List.of(GONE, BOB));
        assertEquals(List.of(
                new SharePanel.Row(ANN.id(), "ann", false, false),
                new SharePanel.Row(BOB.id(), "Bob", true, false),
                new SharePanel.Row(GONE.id(), "Gone", true, true)), rows,
                "the viewer and the builder are never offered; names sort with case ignored; an offline player on the list comes last, ticked");
    }

    @Test
    void anOperatorWhoIsNotTheBuilderSeesTheBuilderLeftOut() {
        List<SharePanel.Row> rows = SharePanel.rows(List.of(ME, BUILDER), ME.id(), Optional.of(BUILDER.id()), List.of());
        assertEquals(List.of(), rows, "with only the builder and the viewer online there is no one to tick");
    }
}
