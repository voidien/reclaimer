package com.voidreclaimer.earth;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.ClimateShieldRaisedEvent;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The Climate Shield: the last build on Earth. Once it is up, storms and the debris belt are over for the planet. It can start when every sector is
 * healed and a Data Monolith stands.
 */
public final class ClimateShield {
    private ClimateShield() {}

    /** Whether it is up over {@code level}. Only Earth has one, and both sides know. */
    public static boolean isUp(Level level) {
        Boolean up = RuinedEarth.is(level) ? level.getExistingDataOrNull(ModAttachments.CLIMATE_SHIELD) : null;
        return up != null && up;
    }

    /** The same from any dimension. */
    public static boolean isUp(MinecraftServer server) {
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        return earth != null && isUp(earth);
    }

    /** Whether work on it can begin. */
    public static boolean canStart(ServerLevel earth) {
        return SectorMap.of(earth).count() == Sectors.COUNT && Monoliths.of(earth).monoliths().stream().anyMatch(MonolithList.Entry::raised);
    }

    /** Puts it up, for good: the weather that was over Earth ends here, and everyone on Earth is told. False if it was up already. */
    public static boolean raise(ServerLevel earth) {
        if (isUp(earth)) {
            return false;
        }
        earth.setData(ModAttachments.CLIMATE_SHIELD, true);
        earth.setData(ModAttachments.CLIMATE_SHIELD_AT, earth.getGameTime());
        SpaceWeatherTicker.stop(earth);
        NeoForge.EVENT_BUS.post(new ClimateShieldRaisedEvent(earth));
        earth.players().forEach(ClimateShield::announceTo);
        return true;
    }

    /**
     * Tells {@code player} it is up: a title and subtitle in the vanilla title's default times, with a sound. Split as "Climate Shield" over "is up. The
     * storms are over." because the title is drawn four times the font's size, and the whole sentence would run off a GUI 427 wide.
     */
    public static void announceTo(ServerPlayer player) {
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.void_reclaimer.shield_up.subtitle")));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.void_reclaimer.shield_up")));
        player.playNotifySound(ModSounds.SHIELD_UP.get(), SoundSource.MASTER, 1f, 1f);
    }

    /** Whether it went up so lately that villagers are still gathering. */
    public static boolean justRaised(ServerLevel earth) {
        return isUp(earth) && earth.getGameTime() - earth.getData(ModAttachments.CLIMATE_SHIELD_AT) < Config.SHIELD_GATHER_TICKS.get();
    }

    /** Takes it down, for the debug command. */
    public static void lower(ServerLevel earth) {
        earth.setData(ModAttachments.CLIMATE_SHIELD, false);
    }
}
