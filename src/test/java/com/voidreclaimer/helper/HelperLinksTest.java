package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class HelperLinksTest {
    private static final BlockPos A = new BlockPos(1, 2, 3);
    private static final BlockPos B = new BlockPos(4, 5, 6);

    @Test
    void linksKeepTheDimensionTheyWereMadeIn() {
        HelperLinks links = HelperLinks.EMPTY.withSource(A).madeIn(Level.NETHER).withDestination(B);
        assertEquals(Optional.of(Level.NETHER), links.dimension(), "adding a destination lost the dimension");
        assertEquals(Optional.of(Level.NETHER), links.withMine(A).dimension());
        assertEquals(Optional.of(Level.NETHER), links.withCollect(A).dimension());
        assertEquals(Optional.of(Level.NETHER), links.withSource(B).dimension());
    }

    @Test
    void linksFitTheDimensionTheyWereMadeInOrNoneWasKept() {
        assertTrue(HelperLinks.EMPTY.withSource(A).fitDimension(Level.OVERWORLD), "links saved before the dimension was kept are taken as anywhere's");
        HelperLinks nether = HelperLinks.EMPTY.withSource(A).madeIn(Level.NETHER);
        assertTrue(nether.fitDimension(Level.NETHER));
        assertFalse(nether.fitDimension(Level.OVERWORLD), "links made in the nether fit the overworld");
    }

    @Test
    void theDimensionIsSavedAndASaveWithNoneStillLoads() {
        HelperLinks links = HelperLinks.EMPTY.withSource(A).withDestination(B).madeIn(Level.END);
        JsonObject saved = HelperLinks.CODEC.encodeStart(JsonOps.INSTANCE, links).getOrThrow().getAsJsonObject();
        assertTrue(saved.has("dimension"));
        assertEquals(links, HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        saved.remove("dimension");
        HelperLinks old = HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(Optional.empty(), old.dimension(), "a save with no dimension did not load as one");
        assertEquals(Optional.of(A), old.source());
        assertEquals(Optional.of(B), old.destination());
    }

    @Test
    void aBareDimensionIdInAHandWrittenComponentIsOurs() {
        JsonObject written = com.google.gson.JsonParser.parseString("{\"source\": [1, 2, 3], \"dimension\": \"deep_space\"}").getAsJsonObject();
        HelperLinks links = HelperLinks.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow();
        assertEquals(Optional.of(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer", "deep_space"))), links.dimension());
        written.addProperty("dimension", "minecraft:the_nether");
        assertEquals(Optional.of(Level.NETHER), HelperLinks.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow().dimension());
    }

    @Test
    void theDimensionTravelsToTheClientWithTheItem() {
        HelperLinks links = HelperLinks.EMPTY.withMine(A).withDestination(B).madeIn(Level.NETHER);
        ByteBuf buffer = Unpooled.buffer();
        HelperLinks.STREAM_CODEC.encode(buffer, links);
        assertEquals(links, HelperLinks.STREAM_CODEC.decode(buffer));
        buffer = Unpooled.buffer();
        HelperLinks.STREAM_CODEC.encode(buffer, HelperLinks.EMPTY);
        assertEquals(HelperLinks.EMPTY, HelperLinks.STREAM_CODEC.decode(buffer));
    }

    @Test
    void aRepairPadReplacesEveryOtherLinkAndCountsAsAWholeJob() {
        HelperLinks ferry = HelperLinks.EMPTY.withSource(A).withDestination(B).madeIn(Level.NETHER);
        HelperLinks repair = ferry.withRepair(A);
        assertEquals(Optional.of(A), repair.repair());
        assertTrue(repair.source().isEmpty() && repair.destination().isEmpty() && repair.mine().isEmpty() && repair.collect().isEmpty(),
                "a repair link kept another job's links: " + repair);
        assertEquals(Optional.of(Level.NETHER), repair.dimension(), "a repair link lost the dimension");
        assertTrue(repair.repairing() && repair.complete(), "a pad alone is not a whole repair job");
        assertFalse(repair.withSource(B).repairing() || repair.withMine(B).repairing() || repair.withCollect(B).repairing(),
                "another job's link left the repair pad in place");
        assertFalse(ferry.repairing());
    }

    @Test
    void theRepairPadIsSavedAndASaveFromBeforeItStillLoads() {
        HelperLinks links = HelperLinks.EMPTY.withRepair(B).madeIn(Level.END);
        JsonObject saved = HelperLinks.CODEC.encodeStart(JsonOps.INSTANCE, links).getOrThrow().getAsJsonObject();
        assertTrue(saved.has("repair"));
        assertEquals(links, HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        // A drone's links written before PR 7: no repair field, and the rest as it was.
        JsonObject before = com.google.gson.JsonParser.parseString("{\"source\": [1, 2, 3], \"destination\": [4, 5, 6]}").getAsJsonObject();
        HelperLinks old = HelperLinks.CODEC.parse(JsonOps.INSTANCE, before).getOrThrow();
        assertEquals(HelperLinks.EMPTY.withSource(A).withDestination(B), old);
        assertFalse(old.repairing());
        ByteBuf buffer = Unpooled.buffer();
        HelperLinks.STREAM_CODEC.encode(buffer, links);
        assertEquals(links, HelperLinks.STREAM_CODEC.decode(buffer), "the repair pad did not travel to the client");
    }

    @Test
    void aWatchPadReplacesEveryOtherLinkAndIsSavedAndASaveFromBeforeItStillLoads() {
        HelperLinks repair = HelperLinks.EMPTY.withRepair(A).madeIn(Level.NETHER);
        HelperLinks watch = repair.withWatch(B);
        assertEquals(Optional.of(B), watch.watch());
        assertTrue(watch.repair().isEmpty() && watch.source().isEmpty() && watch.destination().isEmpty() && watch.mine().isEmpty()
                && watch.collect().isEmpty(), "a watch link kept another job's links: " + watch);
        assertEquals(Optional.of(Level.NETHER), watch.dimension(), "a watch link lost the dimension");
        assertTrue(watch.watching() && watch.complete(), "a pad alone is not a whole watch job");
        assertFalse(watch.withRepair(A).watching() || watch.withSource(A).watching() || watch.withMine(A).watching() || watch.withCollect(A).watching(),
                "another job's link left the watch pad in place");
        assertFalse(repair.watching());
        JsonObject saved = HelperLinks.CODEC.encodeStart(JsonOps.INSTANCE, watch).getOrThrow().getAsJsonObject();
        assertTrue(saved.has("watch"), "the watch pad was not saved: " + saved);
        assertEquals(watch, HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        // A drone's links written before the watch drone: no watch field, and the rest as it was.
        JsonObject before = com.google.gson.JsonParser.parseString("{\"repair\": [4, 5, 6]}").getAsJsonObject();
        HelperLinks old = HelperLinks.CODEC.parse(JsonOps.INSTANCE, before).getOrThrow();
        assertEquals(HelperLinks.EMPTY.withRepair(B), old);
        assertFalse(old.watching());
        ByteBuf buffer = Unpooled.buffer();
        HelperLinks.STREAM_CODEC.encode(buffer, watch);
        assertEquals(watch, HelperLinks.STREAM_CODEC.decode(buffer), "the watch pad did not travel to the client");
    }

    private static final java.util.UUID SHIP = new java.util.UUID(1L, 2L);

    @Test
    void theShipsOfTheLinksAreSavedAndTravelAndASaveWithoutThemStillLoads() {
        HelperLinks links = HelperLinks.EMPTY.withSource(A).withDestination(B).madeIn(Level.END).withShips(java.util.Map.of(B, SHIP));
        assertEquals(java.util.Map.of(B, SHIP), links.ships());
        JsonObject saved = HelperLinks.CODEC.encodeStart(JsonOps.INSTANCE, links).getOrThrow().getAsJsonObject();
        assertTrue(saved.has("ships"), "the ships were not saved");
        assertEquals(links, HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        ByteBuf buffer = Unpooled.buffer();
        HelperLinks.STREAM_CODEC.encode(buffer, links);
        assertEquals(links, HelperLinks.STREAM_CODEC.decode(buffer), "the ships did not travel with the item");
        saved.remove("ships");
        HelperLinks old = HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(java.util.Map.of(), old.ships(), "a save from before the ships did not load with none");
        assertEquals(links.withoutShips(), old);
        assertFalse(HelperLinks.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow().getAsJsonObject().has("ships"),
                "links with no ships saved an empty list");
    }

    @Test
    void aShipListThatCantBeReadLoadsAsNoneAndKeepsTheLinks() {
        JsonObject written = com.google.gson.JsonParser.parseString("{\"source\": [1, 2, 3], \"ships\": [{\"pos\": \"x\"}]}").getAsJsonObject();
        HelperLinks links = HelperLinks.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow();
        assertEquals(Optional.of(A), links.source());
        assertEquals(java.util.Map.of(), links.ships());
    }

    @Test
    void onlyThePlacesTheLinksNameKeepAShipAndANewLinkDropsItsOld() {
        HelperLinks links = HelperLinks.EMPTY.withSource(A).withDestination(B).withShips(java.util.Map.of(A, SHIP, B, SHIP, new BlockPos(9, 9, 9), SHIP));
        assertEquals(java.util.Map.of(A, SHIP, B, SHIP), links.ships(), "a place no link names kept a ship");
        assertEquals(java.util.Map.of(B, SHIP), links.withSource(new BlockPos(7, 7, 7)).ships(), "a dropped source kept its ship");
        assertEquals(java.util.Map.of(A, SHIP), links.withDestination(B).ships(), "a destination set again kept its old ship");
        assertEquals(java.util.Map.of(B, SHIP), links.withMine(A).ships(), "a mine point at the old source took its ship");
        assertEquals(java.util.Map.of(), links.withRepair(A).ships());
        assertEquals(links.ships(), links.madeIn(Level.NETHER).ships(), "the dimension lost the ships");
    }

    @Test
    void aSavedShipOfAPlaceNoLinkNamesIsDroppedAsTheSyncedCopyDropsIt() {
        HelperLinks links = HelperLinks.EMPTY.withSource(A).withDestination(B).withShips(java.util.Map.of(A, SHIP, B, SHIP));
        JsonObject saved = HelperLinks.CODEC.encodeStart(JsonOps.INSTANCE, links).getOrThrow().getAsJsonObject();
        assertTrue(saved.remove("destination") != null, "the save had no destination to take out");
        HelperLinks loaded = HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(java.util.Map.of(A, SHIP), loaded.ships(), "a saved ship of a place no link names was kept");
        ByteBuf buffer = Unpooled.buffer();
        HelperLinks.STREAM_CODEC.encode(buffer, loaded);
        assertEquals(loaded, HelperLinks.STREAM_CODEC.decode(buffer), "the synced copy differs from the saved item");
        assertEquals(java.util.Map.of(), new HelperLinks(Optional.of(A), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), java.util.Map.of(B, SHIP)).ships(), "the full constructor kept a ship of a place no link names");
    }

    private static final java.util.UUID NEW_SHIP = new java.util.UUID(7, 7);
    private static final java.util.UUID OTHER_SHIP = new java.util.UUID(8, 8);

    @Test
    void linksAllAboardAShipThatCrossedAreItsBlocksThereAndOfThatLevel() {
        HelperLinks links = HelperLinks.EMPTY.withSource(A).withDestination(B).madeIn(Level.END).withShips(java.util.Map.of(A, SHIP));
        HelperLinks there = links.crossed(pos -> true, pos -> pos.offset(100, 0, 0), Optional.of(NEW_SHIP), Level.END, Level.OVERWORLD);
        assertEquals(Optional.of(A.offset(100, 0, 0)), there.source());
        assertEquals(Optional.of(B.offset(100, 0, 0)), there.destination());
        assertEquals(java.util.Map.of(A.offset(100, 0, 0), NEW_SHIP, B.offset(100, 0, 0), NEW_SHIP), there.ships(), "a link names the ship that is gone, or none");
        assertTrue(there.fitDimension(Level.OVERWORLD) && !there.fitDimension(Level.END), "the links are not of the level the ship is in: " + there.dimension());
        HelperLinks pad = HelperLinks.EMPTY.withRepair(A).crossed(pos -> true, pos -> B, Optional.of(NEW_SHIP), Level.END, Level.OVERWORLD);
        assertEquals(Optional.of(B), pad.repair());
        assertEquals(Optional.of(B), HelperLinks.EMPTY.withWatch(A).crossed(pos -> true, pos -> B, Optional.empty(), Level.END, Level.OVERWORLD).watch());
        HelperLinks loose = links.crossed(pos -> true, pos -> pos, Optional.empty(), Level.END, Level.OVERWORLD);
        assertEquals(java.util.Map.of(), loose.ships(), "a hull in loose blocks is no ship");
    }

    @Test
    void aLinkLeftBehindKeepsTheLinksOfTheLevelItIsInUntilTheShipIsBack() {
        HelperLinks links = HelperLinks.EMPTY.withSource(A).withDestination(B).withShips(java.util.Map.of(A, SHIP, B, OTHER_SHIP));
        BlockPos moved = A.offset(100, 0, 0);
        HelperLinks away = links.crossed(A::equals, pos -> pos.offset(100, 0, 0), Optional.of(NEW_SHIP), Level.END, Level.OVERWORLD);
        assertEquals(Optional.of(moved), away.source());
        assertEquals(Optional.of(B), away.destination(), "the link left behind was moved");
        assertEquals(java.util.Map.of(moved, NEW_SHIP, B, OTHER_SHIP), away.ships());
        assertEquals(Optional.of(Level.END), away.dimension(), "links with no level kept take the one they were left in");
        HelperLinks back = away.crossed(moved::equals, pos -> A, Optional.of(SHIP), Level.OVERWORLD, Level.END);
        assertEquals(links.madeIn(Level.END), back, "the way back does not give the links the drone set out with");
    }

    @Test
    void noLinksStayNoneThroughACrossing() {
        assertEquals(HelperLinks.EMPTY, HelperLinks.EMPTY.crossed(pos -> true, pos -> B, Optional.of(SHIP), Level.END, Level.OVERWORLD));
    }

    /** The berths of a docked ship's blocks are saved, travel and are dropped as the ships are; a save from before them has none. */
    @Test
    void theBerthsAreKeptAsTheShipsAre() {
        var berth = new HelperLinks.Berth(OTHER_SHIP, new BlockPos(20, 21, 22));
        HelperLinks links = HelperLinks.EMPTY.withSource(A).withDestination(B).madeIn(Level.END).withShips(java.util.Map.of(A, SHIP, B, SHIP))
                .withBerths(java.util.Map.of(B, berth, new BlockPos(9, 9, 9), berth));
        assertEquals(java.util.Map.of(B, berth), links.berths(), "a place no link names has a berth");
        JsonObject saved = HelperLinks.CODEC.encodeStart(JsonOps.INSTANCE, links).getOrThrow().getAsJsonObject();
        assertEquals(links, HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        ByteBuf buffer = Unpooled.buffer();
        HelperLinks.STREAM_CODEC.encode(buffer, links);
        assertEquals(links, HelperLinks.STREAM_CODEC.decode(buffer), "the berths did not travel with the item");
        assertEquals(links.berths(), links.withSource(new BlockPos(7, 7, 7)).madeIn(Level.NETHER).withShips(java.util.Map.of()).berths(), "another link's change lost it");
        assertEquals(java.util.Map.of(), links.withDestination(B).berths(), "a destination set again kept its old berth");
        assertEquals(java.util.Map.of(), links.withoutShips().berths());
        BlockPos moved = B.offset(100, 0, 0);
        assertEquals(java.util.Map.of(moved, berth), links.crossed(B::equals, pos -> moved, Optional.of(NEW_SHIP), Level.END, Level.END).berths(), "moved, it lost its berth");
        saved.add("berths", com.google.gson.JsonParser.parseString("[{\"pos\": 4}]"));
        assertEquals(links.withBerths(java.util.Map.of()), HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow(), "berths that can't be read took the links along");
        saved.remove("berths");
        assertEquals(links.withBerths(java.util.Map.of()), HelperLinks.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }
}
