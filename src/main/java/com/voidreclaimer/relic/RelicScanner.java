package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.RelicScanPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A sensor that reaches far past the beacons and says how big each wreck is: a ping marks the nearest of each size. It is dear to make and to
 * use, as the owner asked: it takes Void Alloy, and each ping costs a large share of a body's energy, with a wait before the next.
 */
public final class RelicScanner {
    /** The sizes it tells apart, by the longest a design comes. */
    public enum Size { SMALL, MEDIUM, LARGE, HUGE }

    private static final int SMALL_UP_TO = 20;
    private static final int MEDIUM_UP_TO = 40;
    private static final int LARGE_UP_TO = 70;
    private static final int TICKS_PER_SECOND = 20;

    /** The nearest wreck of a size, and the kind of signal its beacon sends ({@link com.voidreclaimer.api.relic.RelicSignal}). */
    public record Mark(BlockPos at, int size, net.minecraft.resources.ResourceLocation signal) {}

    private RelicScanner() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/relic_scanner} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.RELIC_SCANNER_MODULES));
    }

    public static Size sizeOf(int longest) {
        return longest <= SMALL_UP_TO ? Size.SMALL : longest <= MEDIUM_UP_TO ? Size.MEDIUM : longest <= LARGE_UP_TO ? Size.LARGE : Size.HUGE;
    }

    /** The nearest wreck of each size within {@code range} of {@code from} that still has something to give, biggest first. */
    public static List<Mark> scan(ServerLevel level, BlockPos from, int range) {
        RelicField field = Relics.fieldOf(level);
        if (field == null) {
            return List.of();
        }
        RelicsCleared cleared = level.getData(ModAttachments.RELICS_CLEARED);
        List<Relics.Entry> designs = Relics.designs(level);
        Map<Size, Mark> nearest = new LinkedHashMap<>();
        for (RelicField.Spot spot : field.near(from.getX(), from.getZ(), range)) {
            Relics.Entry entry = cleared.has(spot.regionX(), spot.regionZ()) ? null : Relics.designOf(spot, field.distance(spot.at()), designs);
            if (entry != null) {
                Size size = sizeOf(entry.design().shape().maxLength());
                nearest.putIfAbsent(size, new Mark(spot.at(), size.ordinal(), entry.design().signal()));
            }
        }
        List<Mark> marks = new ArrayList<>(nearest.values());
        marks.sort((a, b) -> b.size() - a.size());
        return marks;
    }

    /** A ping, asked for by a key. */
    public static void ping(ServerPlayer player) {
        if (!has(player) || player.getCooldowns().isOnCooldown(ModItems.RELIC_SCANNER.get())) {
            return;
        }
        float cost = Config.RELIC_SCAN_ENERGY.get().floatValue();
        if (!Energy.isExempt(player) && (!Energy.canPowerSystems(player) || player.getData(ModAttachments.ENERGY).energy() < cost)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.relic_scanner.no_power").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Energy.consume(player, cost);
        player.getCooldowns().addCooldown(ModItems.RELIC_SCANNER.get(), Config.RELIC_SCAN_COOLDOWN.get() * TICKS_PER_SECOND);
        player.level().playSound(null, player.blockPosition(), ModSounds.PROSPECTOR_PING.get(), SoundSource.PLAYERS, 0.8f, 0.6f);
        PacketDistributor.sendToPlayer(player, new RelicScanPayload.Result(scan(player.serverLevel(), player.blockPosition(), Config.RELIC_SCAN_RANGE.get())));
    }
}
