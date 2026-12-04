package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.gametest.ShowcaseChecks;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.space.ModDimensions;
import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * A GameTest for every showcase exhibit that builds Sable ships ({@link ShowcaseChecks}), in the Aeronautics suite: {@code
 * tools/gametest.sh aero ShowcaseAero}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
public class ShowcaseAeroGameTests {
    @GameTestGenerator
    public static Collection<TestFunction> exhibits() {
        return ShowcaseChecks.tests(AeronauticsGameTests.NAMESPACE + ":empty",
                exhibit -> exhibit.wing() != Wing.EARTH && exhibit.dimension() == ModDimensions.DEEP_SPACE && exhibit.needsSable());
    }
}
