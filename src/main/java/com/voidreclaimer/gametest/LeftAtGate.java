package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Test infrastructure only: after every GameTest batch, takes away each vessel the batch left where ships come out of the portal on ruined
 * Earth, and names the test that left it ({@code VR_LEFT_AT_GATE}; the owner's answer of 2026-12-24, n1224a-idea-left-vessel-landing). Every
 * portal test's ship comes out at that one gate, so one left there turned back or moved the ships of about a dozen later tests, which then
 * failed for it in two full runs, with nothing said of the test at fault.
 *
 * <p>The test at fault is the one whose own code made the ship ({@code GameTestRunningMixin} says whose code runs), or made one of the same
 * name in another level: a crossing makes a new ship, which keeps the name. One made by none is laid at the door of the batch's tests.
 */
public final class LeftAtGate {
    /** How far from the middle of Earth, where the gate stands, a ship is in the way of one that comes out (x and z). */
    static final double REACH = 96;
    /** How many tests of a batch a line names when none is known to have made the ship. */
    private static final int NAMED = 5;

    private record Made(SubLevel ship, String test) {}

    /** The ships made by a test's own code in the batch now running, and by which. On the server thread only. */
    private static final List<Made> MADE = new ArrayList<>();
    /** The ships near the gate as the batch now running started. */
    private static final Set<UUID> AT_START = new HashSet<>();
    @Nullable
    private static String running;

    static {
        WarmRuns.onBegin(() -> {
            MADE.clear();
            AT_START.clear();
        });
    }

    private LeftAtGate() {}

    /** Runs {@code tick} as the code of the test {@code name}. */
    public static void run(@Nullable String name, Runnable tick) {
        String before = running;
        running = name;
        try {
            tick.run();
        } finally {
            running = before;
        }
    }

    /** A ship came to a level: {@link LeftBehind#watchVessels} tells of each. */
    static void added(SubLevel ship) {
        if (running != null) {
            MADE.add(new Made(ship, running));
        }
    }

    public static void beforeBatch(MinecraftServer server) {
        MADE.clear();
        AT_START.clear();
        near(server).forEach(ship -> AT_START.add(ship.getUniqueId()));
    }

    /**
     * Takes away the ships near the gate that were not there as the batch began, and logs a line that names each. A restart test's first
     * half keeps its ships: the second half reads them from the save.
     */
    public static void afterBatch(String batch, Collection<String> tests, MinecraftServer server) {
        if (tests.stream().noneMatch(test -> test.toLowerCase(Locale.ROOT).endsWith("beforerestart"))) {
            String line = takeAway(batch, tests, server);
            if (line != null) {
                VoidReclaimer.LOGGER.warn(line);
            }
        }
        MADE.clear();
    }

    /** Takes them away; the line for the log, or null with none. The words tools grep for: "VR_LEFT_AT_GATE after batch". */
    @Nullable
    public static String takeAway(String batch, Collection<String> tests, MinecraftServer server) {
        List<String> each = new ArrayList<>();
        for (SubLevel ship : near(server)) {
            if (AT_START.contains(ship.getUniqueId())) {
                continue;
            }
            var at = ship.logicalPose().position();
            each.add(String.format(Locale.ROOT, "%s (%s) at %.0f %.0f %.0f, left by %s", ship.getName() == null ? "unnamed" : ship.getName(),
                    ship.getUniqueId().toString().substring(0, 8), at.x(), at.y(), at.z(), leftBy(ship, tests)));
            SubLevelContainer.getContainer(ship.getLevel()).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
        return each.isEmpty() ? null : "VR_LEFT_AT_GATE after batch " + batch + ": " + each.size()
                + " left where ships come out on Earth, taken away: " + String.join("; ", each);
    }

    private static String leftBy(SubLevel ship, Collection<String> tests) {
        for (Made made : MADE) {
            if (made.ship() == ship || ship.getName() != null && ship.getName().equals(made.ship().getName())) {
                return made.test();
            }
        }
        List<String> some = tests.stream().limit(NAMED).toList();
        return "one of " + String.join(", ", some) + (tests.size() > some.size() ? " and " + (tests.size() - some.size()) + " more" : "");
    }

    private static List<SubLevel> near(MinecraftServer server) {
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        SubLevelContainer ships = earth == null ? null : SubLevelContainer.getContainer(earth);
        List<SubLevel> near = new ArrayList<>();
        if (ships != null) {
            for (SubLevel ship : ships.getAllSubLevels()) {
                var at = ship.logicalPose().position();
                if (!ship.isRemoved() && Math.abs(at.x()) <= REACH && Math.abs(at.z()) <= REACH) {
                    near.add(ship);
                }
            }
        }
        return near;
    }
}
