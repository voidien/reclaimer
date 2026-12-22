package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.discovery.RogueWreckDiscovery;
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

    /**
     * The nearest wreck of each size within {@code range} of {@code from} (across the plane) that still has something to give, biggest first:
     * the relic regions' wrecks, and the rogue wrecks drifting by ({@code discovery/RogueWreckDiscovery}, under way or left over).
     */
    public static List<Mark> scan(ServerLevel level, BlockPos from, int range) {
        List<Candidate> found = new ArrayList<>();
        RelicField field = Relics.fieldOf(level);
        if (field != null) {
            RelicsCleared cleared = level.getData(ModAttachments.RELICS_CLEARED);
            List<Relics.Entry> designs = Relics.designs(level);
            for (RelicField.Spot spot : field.near(from.getX(), from.getZ(), range)) {
                Relics.Entry entry = cleared.has(spot.regionX(), spot.regionZ()) ? null : Relics.designOf(spot, field.distance(spot.at()), designs);
                if (entry != null) {
                    found.add(new Candidate(spot.at(), entry.design().shape().maxLength(), entry.design().signal()));
                }
            }
        }
        for (RogueWreckDiscovery.Heard rogue : RogueWreckDiscovery.heard(level)) {
            found.add(new Candidate(BlockPos.containing(rogue.at()), rogue.length(), rogue.signal()));
        }
        return nearestOfEachSize(found, from, range);
    }

    /** A wreck the scanner could mark: where, its longest side, its signal. */
    public record Candidate(BlockPos at, int length, net.minecraft.resources.ResourceLocation signal) {}

    /** The nearest of {@code found} of each size within {@code range} of {@code from} across the plane, biggest first; pure. */
    public static List<Mark> nearestOfEachSize(List<Candidate> found, BlockPos from, int range) {
        Map<Size, Mark> nearest = new LinkedHashMap<>();
        found.stream().filter(c -> plane(c.at(), from) <= range).sorted(java.util.Comparator.comparingDouble(c -> plane(c.at(), from))).forEach(c -> {
            Size size = sizeOf(c.length());
            nearest.putIfAbsent(size, new Mark(c.at(), size.ordinal(), c.signal()));
        });
        List<Mark> marks = new ArrayList<>(nearest.values());
        marks.sort((a, b) -> b.size() - a.size());
        return marks;
    }

    private static double plane(BlockPos at, BlockPos from) {
        return Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ());
    }

    /** A ping, asked for by a key; the player is told when none went out, and when one found nothing. */
    public static void ping(ServerPlayer player) {
        Component said = pinged(player);
        if (said != null) {
            player.displayClientMessage(said, true);
        }
    }

    /** Sends a ping if one may go out, and returns the line for the player: null with no scanner fitted, or when the marks say it all. */
    @javax.annotation.Nullable
    public static Component pinged(ServerPlayer player) {
        if (!has(player)) {
            return null;
        }
        float wait = player.getCooldowns().getCooldownPercent(ModItems.RELIC_SCANNER.get(), 0f);
        if (wait > 0f) {
            return line("waiting", Math.max(1, (int) Math.ceil(wait * Config.RELIC_SCAN_COOLDOWN.get())));
        }
        float cost = Config.RELIC_SCAN_ENERGY.get().floatValue();
        if (!Energy.isExempt(player) && (!Energy.canPowerSystems(player) || player.getData(ModAttachments.ENERGY).energy() < cost)) {
            return line("no_power");
        }
        Energy.consume(player, cost);
        player.getCooldowns().addCooldown(ModItems.RELIC_SCANNER.get(), Config.RELIC_SCAN_COOLDOWN.get() * TICKS_PER_SECOND);
        player.level().playSound(null, player.blockPosition(), ModSounds.PROSPECTOR_PING.get(), SoundSource.PLAYERS, 0.8f, 0.6f);
        int range = Config.RELIC_SCAN_RANGE.get();
        List<Mark> marks = scan(player.serverLevel(), player.blockPosition(), range);
        PacketDistributor.sendToPlayer(player, new RelicScanPayload.Result(marks));
        return marks.isEmpty() ? line("nothing", range) : null;
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("message.void_reclaimer.relic_scanner." + key, args).withStyle(ChatFormatting.GRAY);
    }
}
