package com.voidreclaimer.debug.showcase.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloText;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The deep space wing's exhibits fit their slots and their labels, and the dust cloud exhibit finds the same cloud every time. */
class SpaceWingTest {
    @Test
    void everyLabelFitsAHoloProjector() {
        List<String> long_ = new ArrayList<>();
        for (Exhibit exhibit : SpaceWing.exhibits()) {
            int lines = exhibit.label().stream().mapToInt(line -> HoloText.wrap(line).size()).sum();
            if (lines > HoloDisplay.MAX_LINES) {
                long_.add(exhibit.id() + " has " + lines + " lines");
            }
        }
        assertEquals(List.of(), long_);
    }

    @Test
    void everyRoomStaysInItsSlotAndNoSlotIsShared() {
        List<String> wrong = new ArrayList<>();
        Set<Integer> taken = new HashSet<>();
        for (Exhibit exhibit : SpaceWing.exhibits()) {
            assertEquals(Wing.SPACE, exhibit.wing(), exhibit.id());
            BoundingBox room = exhibit.bounds().at(exhibit.slotAnchor(ShowcaseGrid.WORLD));
            BoundingBox slot = ShowcaseGrid.WORLD.reserved(exhibit.wing(), exhibit.slot(), exhibit.span());
            if (room.minX() < slot.minX() || room.maxX() > slot.maxX() || room.minY() < slot.minY() || room.maxY() > slot.maxY()
                    || room.minZ() < slot.minZ() || room.maxZ() > slot.maxZ()) {
                wrong.add(exhibit.id() + "'s room " + room + " leaves its slot " + slot);
            }
            for (int n = exhibit.slot(); n < exhibit.slot() + exhibit.span(); n++) {
                if (!taken.add(n)) {
                    wrong.add(exhibit.id() + " shares slot " + n);
                }
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyWreckDesignOfTodayHasAnExhibit() {
        List<String> designs = RelicExhibit.ALL.stream().map(exhibit -> exhibit.design().path()).sorted().toList();
        assertEquals(List.of("ark", "cargo_section", "comms_buoy", "crashed_skiff", "crashed_transport", "escape_pod", "great_ark", "great_mind", "hulk",
                "lattice", "node", "overseer", "probe", "skiff", "transport"), designs);
        assertEquals(designs, RelicExhibit.ALL.stream().sorted(java.util.Comparator.comparingInt(RelicExhibit::slot)).map(e -> e.design().path()).toList(),
                "slots follow the ids");
    }

    @Test
    void theDustCloudIsTheNearestWithItsMiddleInReach() {
        DustField field = new DustField(1234L);
        BlockPos from = new BlockPos(400_000, 600, 0);
        Optional<DustCloud> chosen = DustCloudExhibit.choose(field, from, -2000, 1990);
        assertTrue(chosen.isPresent(), "a cloud lies within reach");
        Vec3 here = Vec3.atCenterOf(from);
        double best = field.cloudsAround(here, DustCloudExhibit.REACH).stream().filter(cloud -> cloud.center().y >= -2000 && cloud.center().y <= 1990)
                .mapToDouble(cloud -> cloud.center().distanceTo(here)).min().orElseThrow();
        assertEquals(best, chosen.get().center().distanceTo(here), 1e-9);
        assertEquals(chosen, DustCloudExhibit.choose(new DustField(1234L), from, -2000, 1990), "the same every time");
        assertTrue(field.sample(chosen.get().center()).inCloud(), "its middle is in it");
    }

    @Test
    void theDustCloudNeverStandsAmongTheShowcasesRows() {
        for (long seed = 0; seed < 40; seed++) {
            DustField field = new DustField(seed);
            Optional<DustCloud> chosen = DustCloudExhibit.choose(field, ShowcaseGrid.WORLD.anchor(Wing.SPACE, 2, 1), -2000, 1990);
            chosen.ifPresent(cloud -> assertFalse(DustCloudExhibit.inShowcase(cloud.center()), "seed " + cloud.center()));
        }
        assertTrue(DustCloudExhibit.inShowcase(Vec3.atCenterOf(ShowcaseGrid.WORLD.anchor(Wing.FACTORY, 10, 1))));
        assertFalse(DustCloudExhibit.inShowcase(Vec3.atCenterOf(ShowcaseGrid.WORLD.anchor(Wing.FACTORY, 10, 1)).add(0, 1000, 0)));
    }
}
