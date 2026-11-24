package com.voidreclaimer.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class CoreChargingTest {
    @Test
    void sunlightAddsAChargeAfterEnoughLitTicks() {
        CoreCharging.State state = new CoreCharging.State(0, 0);
        int updates = 0;
        while (state.charges() == 0) {
            state = CoreCharging.sunTick(state.charges(), state.progress(), 20, 15, 12_000);
            updates++;
        }
        assertEquals(600, updates, "12000 ticks at full light");
        // Deep space's dim sun (10/15) takes 1.5x as long.
        state = new CoreCharging.State(0, 0);
        updates = 0;
        while (state.charges() == 0) {
            state = CoreCharging.sunTick(state.charges(), state.progress(), 20, 10, 12_000);
            updates++;
        }
        assertEquals(900, updates);
    }

    @Test
    void darknessAndFullCoresDontCharge() {
        assertEquals(new CoreCharging.State(1, 50), CoreCharging.sunTick(1, 50, 20, 0, 12_000));
        assertEquals(new CoreCharging.State(CoreCharging.MAX_CHARGES, 0),
                CoreCharging.sunTick(CoreCharging.MAX_CHARGES, 500, 20, 15, 12_000));
    }

    @Test
    void coreListAddsReplacesRemovesAndValidatesSelection() {
        GlobalPos a = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
        GlobalPos b = GlobalPos.of(Level.OVERWORLD, new BlockPos(4, 5, 6));
        BackupCoreList list = BackupCoreList.EMPTY
                .with(new BackupCoreList.Entry(a, "Alpha", 1))
                .with(new BackupCoreList.Entry(b, "Beta", 0))
                .with(new BackupCoreList.Entry(a, "Alpha", 3));
        assertEquals(2, list.cores().size());
        assertEquals(3, list.get(a).orElseThrow().charges());
        assertFalse(list.isFull());

        GlobalPos unknown = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO);
        assertTrue(list.withSelected(Optional.of(unknown)).selected().isEmpty(), "can't select a core you don't own");
        BackupCoreList selected = list.withSelected(Optional.of(b));
        assertEquals(Optional.of(b), selected.selected());
        assertTrue(selected.without(b).selected().isEmpty(), "removing the selected core clears the choice");
        assertTrue(list.with(new BackupCoreList.Entry(unknown, "Gamma", 0)).isFull());
    }

    @Test
    void aCoreThatMovedReplacesWhereItWasAndTheChoiceFollowsIt() {
        GlobalPos world = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
        GlobalPos aboard = GlobalPos.of(Level.OVERWORLD, new BlockPos(20_000_000, 2, 20_000_000));
        GlobalPos other = GlobalPos.of(Level.OVERWORLD, new BlockPos(4, 5, 6));
        java.util.UUID id = new java.util.UUID(1, 2);
        BackupCoreList list = BackupCoreList.EMPTY
                .with(new BackupCoreList.Entry(world, "Alpha", 3, Optional.of(id)))
                .with(new BackupCoreList.Entry(other, "Beta", 0, Optional.of(new java.util.UUID(3, 4))))
                .withSelected(Optional.of(world));
        BackupCoreList moved = list.with(new BackupCoreList.Entry(aboard, "Alpha", 3, Optional.of(id)));
        assertEquals(2, moved.cores().size(), "the core is listed once, where it is now");
        assertTrue(moved.get(world).isEmpty(), "where it was is gone");
        assertEquals(3, moved.get(aboard).orElseThrow().charges());
        assertEquals(Optional.of(aboard), moved.selected(), "the choice for the next respawn follows the core");
        assertTrue(moved.has(new BackupCoreList.Entry(GlobalPos.of(Level.NETHER, BlockPos.ZERO), "", 0, Optional.of(id))), "known by its id anywhere");
        assertFalse(moved.has(new BackupCoreList.Entry(world, "", 0, Optional.of(new java.util.UUID(5, 6)))), "a new core is not an old one");
        BackupCoreList old = BackupCoreList.EMPTY.with(new BackupCoreList.Entry(world, "Old", 1)).withSelected(Optional.of(world));
        assertEquals(Optional.of(world), old.with(new BackupCoreList.Entry(world, "Old", 2, Optional.of(id))).selected(),
                "an entry saved before cores had an id is the same core at the same place");
    }

    @Test
    void aListSavedBeforeCoresHadAnIdStillReadsAndAnIdIsKept() {
        com.google.gson.JsonElement saved = com.google.gson.JsonParser.parseString(
                "{\"cores\":[{\"pos\":{\"dimension\":\"minecraft:overworld\",\"pos\":[1,2,3]},\"name\":\"Old\",\"charges\":2}],"
                        + "\"selected\":{\"dimension\":\"minecraft:overworld\",\"pos\":[1,2,3]}}");
        GlobalPos world = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
        BackupCoreList old = BackupCoreList.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(new BackupCoreList(java.util.List.of(new BackupCoreList.Entry(world, "Old", 2)), Optional.of(world)), old);
        BackupCoreList withId = old.with(new BackupCoreList.Entry(world, "Old", 2, Optional.of(new java.util.UUID(7, 8))));
        var json = BackupCoreList.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, withId).getOrThrow();
        assertEquals(withId, BackupCoreList.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow(), "the id is saved");
    }

    @Test
    void theScreenSaysWhyTheCoreCantCharge() {
        DustData plenty = DustData.EMPTY.with(DustKinds.METALLIC, 50).with(DustKinds.SILICATE, 50);
        assertEquals(Optional.empty(), why(0, plenty), "the button is live: no line");
        Optional<Component> full = why(CoreCharging.MAX_CHARGES, plenty);
        assertEquals("screen.void_reclaimer.core.full", key(full), "full comes first, whatever the dust");
        assertEquals(CoreCharging.MAX_CHARGES, ((TranslatableContents) full.orElseThrow().getContents()).getArgs()[0]);
        Optional<Component> shortOf = why(1, DustData.EMPTY.with(DustKinds.METALLIC, 4).with(DustKinds.SILICATE, 50));
        assertEquals("replicator.void_reclaimer.why.dust", key(shortOf), "dust short, as the Replicator says it");
        assertEquals(6, ((TranslatableContents) shortOf.orElseThrow().getContents()).getArgs()[0]);
        Optional<Component> both = why(1, DustData.EMPTY.with(DustKinds.METALLIC, 4).with(DustKinds.SILICATE, 3));
        assertEquals("replicator.void_reclaimer.why.dusts", key(both), "both kinds short: one line names both");
    }

    @Test
    void theScreenSaysWhenNoSunlightReachesTheCore() {
        assertEquals("screen.void_reclaimer.core.dark", key(CoreCharging.whyNoSun(0, 0)));
        assertEquals(Optional.empty(), CoreCharging.whyNoSun(0, 10), "deep space's dim sun still charges it");
        assertEquals(Optional.empty(), CoreCharging.whyNoSun(CoreCharging.MAX_CHARGES, 0), "a full core says it is full instead");
    }

    @Test
    void theReasonsFitInsideTheCorePanel() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(CoreChargingTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        // The panel is 220 px wide with 10 px either side (client/screen/BackupCoreScreen).
        for (String key : List.of("screen.void_reclaimer.core.full", "screen.void_reclaimer.core.dark")) {
            String line = lang.get(key).getAsString().replace("%s", "3");
            assertTrue(HudShortFormsTest.width(line) <= 200, "\"" + line + "\" is " + HudShortFormsTest.width(line) + " px, wider than 200");
        }
        String dust = lang.get("replicator.void_reclaimer.why.dust").getAsString().replaceFirst("%s", "10").replace("%s", "Silicate");
        assertTrue(HudShortFormsTest.width(dust) <= 200, dust);
        String part = lang.get("replicator.void_reclaimer.why.dust_part").getAsString();
        String both = lang.get("replicator.void_reclaimer.why.dusts").getAsString()
                .replace("%s", part.replaceFirst("%s", "10").replace("%s", "Metallic") + ", " + part.replaceFirst("%s", "10").replace("%s", "Silicate"));
        assertEquals("Needs more: 10 Metallic, 10 Silicate.", both, "both kinds short, as a core with an empty reserve says it");
        assertTrue(HudShortFormsTest.width(both) <= 200, both + " is " + HudShortFormsTest.width(both) + " px, wider than 200");
    }

    private static Optional<Component> why(int charges, DustData dust) {
        return CoreCharging.whyNoCharge(charges, List.of(DustKinds.METALLIC, DustKinds.SILICATE), dust, 1000f,
                kind -> Component.literal(kind.getPath()));
    }

    private static String key(Optional<Component> line) {
        return ((TranslatableContents) line.orElseThrow().getContents()).getKey();
    }
}
