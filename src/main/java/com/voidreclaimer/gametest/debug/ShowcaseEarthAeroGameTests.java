package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.gametest.ShowcaseChecks;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The showcase's Earth airship and rover, Sable ships, so in the Aeronautics suite ({@code tools/gametest.sh aero ShowcaseEarth}): built twice at its
 * real spot on the test world's Earth through the real queue, as {@link ShowcaseEarthGameTests} builds the rest of the wing, and their ships
 * removed afterwards so no later test meets it.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShowcaseEarthAeroGameTests {
    private ShowcaseEarthAeroGameTests() {}

    /** The airship is assembled once, idle, resting on its cradle, and the same built again: one ship, not two. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "showcase_earth_aero")
    public static void showcaseEarthAirship(GameTestHelper helper) {
        Exhibit exhibit = ShowcaseEarthGameTests.exhibit(helper, "earth_airship");
        Site site = ShowcaseEarthGameTests.site(helper, exhibit, Set.of());
        Runnable undo = () -> ShowcaseChecks.removeShips(site);
        ShowcaseEarthGameTests.twice(helper, site, undo, () -> {
            undo.run();
            helper.succeed();
        });
    }

    /** The rover is assembled once, idle, standing on its four tired wheels, and the same built again: one ship, not two. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "showcase_earth_rover")
    public static void showcaseEarthRover(GameTestHelper helper) {
        Exhibit exhibit = ShowcaseEarthGameTests.exhibit(helper, "earth_rover");
        Site site = ShowcaseEarthGameTests.site(helper, exhibit, Set.of());
        Runnable undo = () -> ShowcaseChecks.removeShips(site);
        ShowcaseEarthGameTests.twice(helper, site, undo, () -> {
            undo.run();
            helper.succeed();
        });
    }
}
