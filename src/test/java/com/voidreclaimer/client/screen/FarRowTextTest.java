package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.FarScreenRow;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** The far screens list's row words, as the old far screens list drew them before they moved here (the Control tab's REMOTE rows), read in English from the lang file. */
class FarRowTextTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space"));
    private static final ResourceKey<Level> EARTH = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("ruined_earth"));
    private static final ResourceKey<Level> ODD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("gone_mod", "odd"));
    /** The dimensions this test's language names, as the game's English does. */
    private static final Set<String> NAMED = Set.of("dimension.void_reclaimer.deep_space", "dimension.void_reclaimer.ruined_earth");

    @Test
    void aReadyRowHereSaysItsNameHowFarAndItsSignal() {
        FarScreenRow row = row(SPACE, 1, "station_core", 1240.4, FarScreenRow.READY, 0.8f);
        assertEquals("Station Core, 1240 blocks: 80%", english(label(row, "Station Core")));
        assertEquals("At 1000, 80, -500 in Deep Space", english(where(row)));
    }

    @Test
    void aReadyRowInAnotherDimensionNamesTheDimensionInsteadOfADistance() {
        FarScreenRow row = row(EARTH, 6, "data_monolith", FarScreenRow.NOT_HERE, FarScreenRow.READY, 0.6f);
        assertEquals("Data Monolith, in Ruined Earth: 60%", english(label(row, "Data Monolith")));
    }

    @Test
    void anUnreachableRowSaysWhyAndAKindNoModHasIsAnUnknownMachine() {
        FarScreenRow here = row(SPACE, 3, "probe_launcher", 15400, FarScreenRow.OUT_OF_REACH, 0f);
        assertEquals("Probe Launcher, 15400 blocks: out of reach", english(label(here, "Probe Launcher")));
        FarScreenRow gone = new FarScreenRow(GlobalPos.of(SPACE, new BlockPos(9_000, 80, 0)),
                Optional.of(ResourceLocation.fromNamespaceAndPath("gone_mod", "machine")), 9000, FarScreenRow.OUT_OF_REACH, 0f);
        assertEquals("An unknown machine, 9000 blocks: out of reach", english(label(gone, null)));
        FarScreenRow there = row(EARTH, 7, "fabricator", FarScreenRow.NOT_HERE, FarScreenRow.OUT_OF_REACH, 0f);
        assertEquals("Fabricator, in Ruined Earth: out of reach", english(label(there, "Fabricator")));
    }

    @Test
    void aBlockOfTheShipTheBodyIsAboardIsInReachAtOneBlock() {
        // n1211w-idea-cp-reach-aboard: the orbit scene's Helm, one block from the body, with no relay reaching it.
        FarScreenRow helm = row(SPACE, 2, "helm", 0.6, FarScreenRow.OUT_OF_REACH, 0f);
        assertEquals("Helm, 1 block: out of reach", english(label(helm, "Helm")));
        assertEquals("Helm, 1 block: 100%", english(label(helm.aboard(), "Helm")));
        assertEquals("Helm, 1 block: 100%", english(label(row(SPACE, 2, "helm", 1.4, FarScreenRow.READY, 0.3f).aboard(), "Helm")));
        assertEquals("Helm, 2 blocks: 100%", english(label(row(SPACE, 2, "helm", 1.5, FarScreenRow.OUT_OF_REACH, 0f).aboard(), "Helm")));
        assertEquals("Helm, 0 blocks: 100%", english(label(row(SPACE, 2, "helm", 0.2, FarScreenRow.OUT_OF_REACH, 0f).aboard(), "Helm")));
        // A row aboard a ship that is not loaded stays so: there is no place to read it at.
        FarScreenRow unloaded = row(SPACE, 2, "helm", FarScreenRow.NOT_HERE, FarScreenRow.NOT_LOADED, 0f);
        assertEquals(unloaded, unloaded.aboard());
    }

    @Test
    void aNotLoadedRowGivesItsNameAloneAndAKindNotKnownYetIsAMachine() {
        FarScreenRow row = row(SPACE, 4, "gravity_generator", FarScreenRow.NOT_HERE, FarScreenRow.NOT_LOADED, 0f);
        assertEquals("Gravity Generator: not loaded", english(label(row, "Gravity Generator")));
        FarScreenRow unknown = row(EARTH, 8, null, FarScreenRow.NOT_HERE, FarScreenRow.NOT_LOADED, 0f);
        assertEquals("A machine: not loaded", english(label(unknown, null)));
    }

    @Test
    void aDimensionNoPackNamesStaysAsItsId() {
        FarScreenRow row = row(ODD, 2, "fabricator", FarScreenRow.NOT_HERE, FarScreenRow.OUT_OF_REACH, 0f);
        assertEquals("Fabricator, in gone_mod:odd: out of reach", english(label(row, "Fabricator")));
        assertEquals("At 2000, 80, -1000 in gone_mod:odd", english(where(row)));
    }

    @Test
    void theEmptyListSaysHowAMachineJoinsIt() {
        assertEquals("screen.void_reclaimer.far_screens.empty", ((TranslatableContents) FarRowText.empty().getContents()).getKey());
        assertEquals("No machines yet. A machine joins this list when you place it or open it by hand.", english(FarRowText.empty()));
    }

    private static Component label(FarScreenRow row, String blockName) {
        return FarRowText.label(row, Optional.ofNullable(blockName).map(Component::literal), dimension(row));
    }

    private static Component where(FarScreenRow row) {
        return FarRowText.where(row, dimension(row));
    }

    private static Component dimension(FarScreenRow row) {
        return FarRowText.dimensionName(row.place().dimension().location(), NAMED::contains);
    }

    private static FarScreenRow row(ResourceKey<Level> dimension, int number, String kind, double distance, String status, float strength) {
        return new FarScreenRow(GlobalPos.of(dimension, new BlockPos(number * 1000, 80, -number * 500)), Optional.ofNullable(kind).map(VoidReclaimer::id),
                distance, status, strength);
    }

    /** The text as an English player reads it: keys from the lang file, their arguments filled in, then every appended part. */
    private static String english(Object part) {
        if (!(part instanceof Component component)) {
            return String.valueOf(part);
        }
        StringBuilder out = new StringBuilder();
        if (component.getContents() instanceof TranslatableContents translatable) {
            Object[] args = Arrays.stream(translatable.getArgs()).map(FarRowTextTest::english).toArray();
            out.append(String.format(LANG.get(translatable.getKey()).getAsString(), args));
        } else if (component.getContents() instanceof PlainTextContents plain) {
            out.append(plain.text());
        } else {
            throw new AssertionError("unexpected contents " + component.getContents());
        }
        component.getSiblings().forEach(sibling -> out.append(english(sibling)));
        return out.toString();
    }

    private static final JsonObject LANG = lang();

    private static JsonObject lang() {
        try (Reader in = new InputStreamReader(FarRowTextTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (java.io.IOException failed) {
            throw new IllegalStateException(failed);
        }
    }
}
