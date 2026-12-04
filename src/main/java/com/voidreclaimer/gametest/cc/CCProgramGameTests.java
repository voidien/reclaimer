package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import dan200.computercraft.api.ComputerCraftAPI;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** CC track, item 13: the programs we ship in CC: Tweaked's ROM. {@code ShippedProgramsTest} reads each one beside the code it talks to. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCProgramGameTests {
    private CCProgramGameTests() {}

    /**
     * {@code survey}, {@code vessels}, {@code dock} and {@code vr} are in the ROM every computer mounts at {@code /rom}, with their help pages: CC builds it from
     * {@code data/computercraft/lua/rom} in every data pack, ours among them. CC's own {@code edit} is looked for too, to show the mount is
     * the real ROM.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theSurveyAndVesselsProgramsAreInTheRom(GameTestHelper helper) {
        var rom = ComputerCraftAPI.createResourceMount(helper.getLevel().getServer(), "computercraft", "lua/rom");
        helper.assertTrue(rom != null, "CC gave no ROM mount");
        try {
            helper.assertTrue(rom.exists("programs/edit.lua"), "the mount is not CC's ROM: no programs/edit.lua");
            for (String program : new String[] {"survey", "vessels", "dock", "mine", "vr"}) {
                helper.assertTrue(rom.exists("programs/" + program + ".lua") && rom.getSize("programs/" + program + ".lua") > 0, "no " + program + " program in the ROM");
                helper.assertTrue(rom.exists("help/" + program + ".txt"), "no help page for " + program + " in the ROM");
            }
        } catch (java.io.IOException e) {
            helper.fail("reading the ROM: " + e);
        }
        helper.succeed();
    }
}
