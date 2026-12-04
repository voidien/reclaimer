package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.gametest.ShowcaseChecks;
import com.voidreclaimer.space.ModDimensions;
import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * A GameTest for every showcase exhibit in deep space that needs no Sable ship ({@link ShowcaseChecks}), named {@code showcase_<id>}:
 * a new exhibit is tested without anyone writing a test. Run them with {@code tools/gametest.sh main ShowcaseExhibit}. Earth's are
 * tested in their own batch, and Sable's in the Aeronautics suite ({@link ShowcaseAeroGameTests}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
public class ShowcaseExhibitGameTests {
    @GameTestGenerator
    public static Collection<TestFunction> exhibits() {
        return ShowcaseChecks.tests(VoidReclaimer.MOD_ID + ":empty",
                exhibit -> exhibit.wing() != Wing.EARTH && exhibit.dimension() == ModDimensions.DEEP_SPACE && !exhibit.needsSable());
    }
}
