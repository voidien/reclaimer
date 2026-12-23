package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.api.relic.RelicSignal;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.replicator.Milestones;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * The one line of its story a wreck gives as it wakes (waker-pack), in words that are there already: the first sentence of the log its Data
 * Core gives, or for a wreck with no core the words of its signal, whole. The server says which text; the client, which has the player's
 * language, takes the line out of it ({@link #shown}).
 *
 * @param title  what the line is from: the log's title, or the signal's name
 * @param text   the whole text it is taken from
 * @param signal whether that is a signal's marked words and not a log's
 */
public record WreckWords(Component title, Component text, boolean signal) {
    /** The words of the wreck {@code entry} at {@code spot}. */
    public static WreckWords of(ServerLevel level, RelicField.Spot spot, Relics.Entry entry) {
        boolean core = Relics.blocks(level.getServer(), spot, entry).stream().anyMatch(block -> block.state().is(ModBlocks.RELIC_CORE.get()));
        return of(level.registryAccess(), Archives.of(level.getServer()), entry.design(), core);
    }

    /**
     * With a {@code core}: the next log of its kind still to be decoded, as its core would give, or the kind's last once all are. With none,
     * or a kind that has no log, its signal.
     */
    public static WreckWords of(RegistryAccess access, Archive archive, RelicDesign design, boolean core) {
        List<Archives.Log> logs = core ? Archives.logs(access).stream().filter(log -> log.kind().equals(design.kind())).toList() : List.of();
        if (!logs.isEmpty()) {
            Archives.Log log = Archives.next(access, archive, design.kind()).orElse(logs.getLast());
            return new WreckWords(Milestones.logTitle(access, log.key()), Milestones.logText(access, log.key()), false);
        }
        RelicSignal signal = access.registryOrThrow(VoidReclaimerRegistries.RELIC_SIGNAL).get(design.signal());
        Component name = (signal == null ? new RelicSignal(0xFFFFFF, java.util.Optional.empty()) : signal).nameOf(design.signal());
        return new WreckWords(name, Component.translatableWithFallback(SignalWords.key(design.signal()), ""), true);
    }

    /** The line itself, of {@code text} in the player's own language. */
    public static String shown(String text, boolean signal) {
        return signal ? SignalWords.heard(text, 1.0) : firstSentence(text);
    }

    /** {@code text} up to the end of its first sentence: a stop, a question mark or an exclamation mark before a space. All of it when it has no such end. */
    static String firstSentence(String text) {
        for (int i = 0; i < text.length() - 1; i++) {
            if (".!?".indexOf(text.charAt(i)) >= 0 && Character.isWhitespace(text.charAt(i + 1))) {
                return text.substring(0, i + 1);
            }
        }
        return text;
    }
}
