package com.voidreclaimer.debug.showcase.blocks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.debug.showcase.blocks.BlockCategories.Gallery;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BlockCategoriesTest {
    @Test
    void everyHullPlateGradeAndPaintWithItsSlabAndStairsIsHull() {
        for (String grade : List.of("light_alloy_plating", "hull_plating", "armored_plating", "plum_hull_plating", "cyan_hull_plating",
                "pale_hull_plating", "dark_hull_plating", "hazard_plating", "steel_hull_plating", "freighter_hull_plating", "brass_hull_plating", "tread_plating", "padded_plating", "container_plating", "heat_tile_plating")) {
            for (String path : List.of(grade, grade + "_slab", grade + "_stairs")) {
                assertEquals(Gallery.HULL, BlockCategories.of(path), path);
            }
        }
        for (String path : List.of("viewport", "viewport_pane", "deck_grating", "deck_grating_slab", "hull_frame", "hull_truss", "hull_door",
                "hull_hatch", "sliding_hatch", "iris_hatch", "hull_lamp", "light_strip", "nav_light", "alarm_light", "alarm_panel", "pressure_door", "blast_door", "hangar_door", "airlock_panel", "air_vent", "hull_link")) {
            assertEquals(Gallery.HULL, BlockCategories.of(path), path);
        }
    }

    @Test
    void anOreIsAnOreAndEveryOtherAsteroidBlockIsRock() {
        assertEquals(Gallery.ORES, BlockCategories.of("asteroid_iron_ore"));
        assertEquals(Gallery.ORES, BlockCategories.of("asteroid_void_alloy_ore"));
        for (String path : List.of("asteroid_silicate", "asteroid_ice", "asteroid_carbon", "asteroid_metallic", "rich_asteroid_metallic",
                "asteroid_granite", "asteroid_powder_snow", "asteroid_clear_ice")) {
            assertEquals(Gallery.ASTEROID, BlockCategories.of(path), path);
        }
    }

    @Test
    void theNamedGalleriesTakeTheirBlocks() {
        Map<String, Gallery> named = Map.ofEntries(
                Map.entry("relic_hull", Gallery.RELIC), Map.entry("relic_locker", Gallery.RELIC),
                Map.entry("ashen_slag", Gallery.EARTH), Map.entry("terraforming_spire", Gallery.EARTH), Map.entry("data_monolith", Gallery.EARTH),
                Map.entry("shield_pylon", Gallery.EARTH), Map.entry("bio_engine", Gallery.EARTH),
                Map.entry("helm", Gallery.MACHINES), Map.entry("station_core", Gallery.MACHINES), Map.entry("relay", Gallery.MACHINES),
                Map.entry("electrolyzer", Gallery.MACHINES), Map.entry("launch_controller", Gallery.MACHINES),
                Map.entry("scaffold", Gallery.OTHER), Map.entry("tether_anchor", Gallery.OTHER), Map.entry("kinetic_drive_base", Gallery.OTHER),
                Map.entry("payload_chamber", Gallery.OTHER), Map.entry("magnetic_barrel_nozzle", Gallery.OTHER));
        named.forEach((path, gallery) -> assertEquals(gallery, BlockCategories.of(path), path));
    }

    @Test
    void aBlockNoRuleNamesLandsInTheCatchAll() {
        assertEquals(Gallery.OTHER, BlockCategories.of("something_added_next_month"));
        assertEquals(Gallery.OTHER, BlockCategories.of("helm_top"));
    }

    @Test
    void onlyTheBlocksThatRegisterThemselvesAreFramed() {
        for (String path : List.of("data_monolith", "shield_pylon", "station_core", "relay")) {
            assertTrue(BlockCategories.framed(path), path);
        }
        for (String path : List.of("backup_core", "helm", "monolith_stone", "pylon_stone", "holo_projector")) {
            assertFalse(BlockCategories.framed(path), path);
        }
    }
}
