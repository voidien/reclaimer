package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * The two mixins that keep the addon's storm out of deep space ({@link StormInSpace}) hook the addon's own question "does this level have
 * weather", and are not required: if an update of the addon moved that question they would quietly do nothing and the wind would push
 * flying bodies again (replay finding 69). This reads the addon's classes as the build has them and fails when the hook is gone.
 */
class StormInSpaceTest {
    private static final String ADDON = "de/nightstudio/light_bulb_addon_create_crafts_and__addions/";
    private static final String ASKED = "hasWeather";
    private static final String ASKED_AS = "(Lnet/minecraft/world/level/Level;)Z";

    private static String classText(String path) throws IOException {
        try (InputStream in = StormInSpaceTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, path + " is not on the test classpath: the addon moved or renamed the class");
            return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
        }
    }

    @Test
    void theAddonsClientTickStillAsksWhetherTheLevelHasWeather() throws IOException {
        String tick = classText(ADDON + "client/StormClient.class");
        assertTrue(tick.contains(ASKED) && tick.contains(ASKED_AS) && tick.contains("onClientTick"),
                "StormClient.onClientTick no longer calls Storm.hasWeather(Level): mixin/StormInSpaceMixin hooks nothing");
    }

    @Test
    void theAddonsStormStillPushesInOneMethod() throws IOException {
        String tick = classText(ADDON + "client/StormClient.class");
        assertTrue(tick.contains("push") && tick.contains("(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/phys/Vec3;)V"),
                "StormClient.push(LocalPlayer, Vec3) is gone: mixin/StormInSpaceMixin hooks nothing and a storm slides a body on foot on ruined Earth");
    }

    @Test
    void onRuinedEarthAStormPushesOnlyABodyOnItsThrusters() {
        assertFalse(StormInSpace.pushes(com.voidreclaimer.earth.RuinedEarth.DIMENSION, false), "a storm slides a body on foot on ruined Earth");
        assertTrue(StormInSpace.pushes(com.voidreclaimer.earth.RuinedEarth.DIMENSION, true), "a flying body on ruined Earth feels no storm");
        assertTrue(StormInSpace.pushes(net.minecraft.world.level.Level.OVERWORLD, false), "the addon's storm was changed outside our worlds");
    }

    @Test
    void aStormBlowsNeitherInDeepSpaceNorUnderTheClimateShield() {
        assertTrue(StormInSpace.blows(true, false, false), "a storm on ruined Earth ended before the Climate Shield was up");
        assertFalse(StormInSpace.blows(true, false, true), "a storm blows on under the Climate Shield");
        assertFalse(StormInSpace.blows(true, true, false), "a storm blows in deep space");
        assertFalse(StormInSpace.blows(false, false, false), "a storm blows where the addon has none");
    }

    @Test
    void theAddonsWindSoundStillAsksWhetherTheLevelHasWeather() throws IOException {
        String sound = classText(ADDON + "client/StormClient$WindSound.class");
        assertTrue(sound.contains(ASKED) && sound.contains(ASKED_AS), "StormClient.WindSound.tick no longer calls Storm.hasWeather(Level): mixin/StormSoundInSpaceMixin hooks nothing");
    }

    @Test
    void theAddonStillHasTheQuestion() throws IOException {
        String storm = classText(ADDON + "weather/Storm.class");
        assertTrue(storm.contains(ASKED) && storm.contains(ASKED_AS), "Storm.hasWeather(Level) is gone");
    }

    @Test
    void theAddonsTurbineStillWorksItsWindOutInOnePlace() throws IOException {
        String turbine = classText(ADDON + "blockentity/WindTurbineBlockEntity.class");
        assertTrue(turbine.contains("updateWind") && turbine.contains("(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V") && turbine.contains("lastSentWind"),
                "WindTurbineBlockEntity.updateWind(Level, BlockPos) or its wind fields are gone: mixin/WindInSpaceMixin hooks nothing and turbines find wind in deep space again");
        String config = classText("void_reclaimer.compat.mixins.json");
        int common = config.indexOf("\"mixins\"");
        int client = config.indexOf("\"client\"");
        int listed = config.indexOf("\"WindInSpaceMixin\"");
        assertTrue(listed > common && listed < client, "the turbine works its wind out on the server: WindInSpaceMixin belongs in the config's common list");
    }

    @Test
    void bothMixinsAreListedForTheClient() throws IOException {
        String config = classText("void_reclaimer.compat.mixins.json");
        int client = config.indexOf("\"client\"");
        assertTrue(client >= 0 && config.indexOf("\"StormInSpaceMixin\"") > client && config.indexOf("\"StormSoundInSpaceMixin\"") > client,
                "the storm mixins touch client classes of the addon and must be in the config's client list");
    }
}
