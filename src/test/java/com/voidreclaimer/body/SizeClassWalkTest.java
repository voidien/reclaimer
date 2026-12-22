package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.SizeClass;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A size class's step and walking pace are data (Colossus PR 2, the Calls row n1119m-colossus-walking). */
class SizeClassWalkTest {
    private static SizeClass parse(String json) {
        return SizeClass.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void aSizeClassWithoutTheFieldsKeepsTheBodysOwnStepAndAPlayersPace() {
        SizeClass size = parse("{\"scale\": 2.0, \"rank\": 1}");
        assertEquals(Optional.empty(), size.stepHeight());
        assertEquals(1.0, size.walkPace());
    }

    @Test
    void aSizeClassReadsItsStepAndPaceAndWritesThemBack() {
        SizeClass size = parse("{\"scale\": 5.0, \"rank\": 2, \"step_height\": 1.25, \"walk_pace\": 1.5}");
        assertEquals(Optional.of(1.25), size.stepHeight());
        assertEquals(1.5, size.walkPace());
        JsonObject written = SizeClass.CODEC.encodeStart(JsonOps.INSTANCE, size).getOrThrow().getAsJsonObject();
        assertEquals(1.25, written.get("step_height").getAsDouble());
        assertEquals(1.5, written.get("walk_pace").getAsDouble());
        assertEquals(size, parse(written.toString()));
    }

    @Test
    void aSizeClassAtThePlayersNumbersWritesNeither() {
        JsonObject written = SizeClass.CODEC.encodeStart(JsonOps.INSTANCE, new SizeClass(1.0, 1)).getOrThrow().getAsJsonObject();
        assertFalse(written.has("step_height"), written.toString());
        assertFalse(written.has("walk_pace"), written.toString());
    }

    @Test
    void aSizeTurnsWithItsWeightWhenItSaysSoAndByItsRankWhenItDoesNot() {
        assertFalse(parse("{\"scale\": 1.0, \"rank\": 1}").heavy());
        assertTrue(parse("{\"scale\": 1.0, \"rank\": 2}").heavy());
        SizeClass light = parse("{\"scale\": 1.0, \"rank\": 2, \"turns_with_weight\": false}");
        assertFalse(light.heavy());
        assertTrue(parse("{\"scale\": 1.0, \"rank\": 0, \"turns_with_weight\": true}").heavy());
        assertEquals(light, parse(SizeClass.CODEC.encodeStart(JsonOps.INSTANCE, light).getOrThrow().toString()));
        assertFalse(light.inOrbit().parking().walking(1.0, 1.0).tractorPulling(5.0).heavy(), "a later choice of something else forgot it");
        assertFalse(SizeClass.CODEC.encodeStart(JsonOps.INSTANCE, new SizeClass(1.0, 2)).getOrThrow().getAsJsonObject().has("turns_with_weight"));
    }

    @Test
    void aStepOrPaceOutOfRangeIsAnError() {
        assertTrue(SizeClass.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"scale\": 1.0, \"rank\": 0, \"step_height\": 11.0}")).isError());
        assertTrue(SizeClass.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"scale\": 1.0, \"rank\": 0, \"walk_pace\": 0.0}")).isError());
    }

    @Test
    void walkingKeepsEverythingElseAndOrbitAndParkingKeepTheWalk() {
        SizeClass base = new SizeClass(5.0, 2, 2.0, 2.0);
        SizeClass walking = base.walking(1.25, 1.5);
        assertEquals(new SizeClass(base.scale(), base.rank(), base.name(), base.speedFactor(), base.maxSpeed(), base.storageFactor(),
                base.staysInOrbit(), base.parksAboard(), Optional.of(1.25), 1.5, Optional.empty()), walking);
        SizeClass both = walking.inOrbit().parking();
        assertTrue(both.staysInOrbit());
        assertTrue(both.parksAboard());
        assertEquals(Optional.of(1.25), both.stepHeight());
        assertEquals(1.5, both.walkPace());
    }

    /** A pace of its own leaves the step, and everything else, as it was. */
    @Test
    void aPaceAloneKeepsTheStep() {
        SizeClass base = new SizeClass(0.68, 1, 1.2, 0.75);
        assertEquals(new SizeClass(base.scale(), base.rank(), base.name(), base.speedFactor(), base.maxSpeed(), base.storageFactor(),
                base.staysInOrbit(), base.parksAboard(), Optional.empty(), 0.7, Optional.empty()), base.pacing(0.7));
    }

    @Test
    void theColossusStridesTheDiverWaddlesAndTheOthersWalkAsAPlayer() {
        SizeClass colossus = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.COLOSSUS_SIZE);
        assertEquals(Optional.of(1.25), colossus.stepHeight());
        assertEquals(1.5, colossus.walkPace());
        BuiltinBodies.SIZE_CLASSES.forEach((key, size) -> {
            if (!key.equals(BuiltinBodies.COLOSSUS_SIZE)) {
                assertEquals(Optional.empty(), size.stepHeight(), key.location().toString());
                assertEquals(key.equals(BuiltinBodies.DIVER_SIZE) ? 0.7 : 1.0, size.walkPace(), key.location().toString());
            }
        });
    }
}
