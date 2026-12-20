package com.voidreclaimer.discovery;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.api.discovery.DiscoveryType;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/**
 * The {@code notice} type: as it starts, each player in the level who may see it (has the entry's milestone) is told in chat. Nothing else
 * happens. Its own field: {@code message}, the line to send, else "Detected: NAME".
 */
public record NoticeDiscovery(Optional<Component> message) implements DiscoveryType.Settings {
    public static final String DEFAULT_LINE = "message.void_reclaimer.discovery.notice";

    public static final MapCodec<NoticeDiscovery> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ComponentSerialization.CODEC.optionalFieldOf("message").forGetter(NoticeDiscovery::message)
    ).apply(instance, NoticeDiscovery::new));

    @Override
    public DiscoveryType type() {
        return BuiltinDiscoveryTypes.NOTICE.get();
    }

    @Override
    public CompoundTag start(ServerLevel level, DiscoveryRun run, Discovery entry, RandomSource random) {
        Component line = message.orElseGet(() -> Component.translatable(DEFAULT_LINE, entry.displayName(run.entry())));
        for (ServerPlayer player : DiscoveryTicker.eligible(level, entry)) {
            player.sendSystemMessage(line);
        }
        return new CompoundTag();
    }
}
