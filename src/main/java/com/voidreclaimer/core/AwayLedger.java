package com.voidreclaimer.core;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.link.BodiesAway;
import com.voidreclaimer.link.SeatsAway;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * The overworld's one ledger of what happened to players while they were away, one section for each kind of line: the Backup Cores that
 * went ({@link CoresGone}), the vessel a player logged out aboard ({@link CrewAway}), the Uplink Seat they were linked from
 * ({@link SeatsAway}) and where their parked bodies have got to ({@link BodiesAway}). Each section keeps its own class and rules; this record only shares the save, the codec and the move from the old
 * attachments. It is the overworld's and saved with it, since a player's own data cannot be written while they are away. A next kind of
 * away line is a field here, not another attachment.
 *
 * <p>Before this ledger each of the first three was an attachment of its own ({@code cores_gone}, {@code crew_away}, {@code seats_away}). Those stay
 * registered so a world saved then still reads, and whatever they hold is moved in here as the server starts, or at the first touch after
 * one is set, and they are removed (extensibility rule 9: nothing dropped).
 *
 * @param cores the Backup Cores that went while their owner was away
 * @param crew  the players who logged out aboard a vessel
 * @param seats the Uplink Seats players were linked from as they logged out
 * @param bodies where the parked bodies of the players who are away were last seen
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record AwayLedger(CoresGone cores, CrewAway crew, SeatsAway seats, BodiesAway bodies) {
    public static final AwayLedger EMPTY = new AwayLedger(CoresGone.EMPTY, CrewAway.EMPTY, SeatsAway.EMPTY, BodiesAway.EMPTY);

    /**
     * Each section read on its own: one that cannot be read comes back empty and costs nothing of the others (and inside a section one bad
     * entry costs that entry alone, as each section's codec reads entry by entry).
     */
    public static final Codec<AwayLedger> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            logged("cores_gone", CoresGone.CODEC, CoresGone.EMPTY).optionalFieldOf("cores_gone", CoresGone.EMPTY).forGetter(AwayLedger::cores),
            logged("crew_away", CrewAway.CODEC, CrewAway.EMPTY).optionalFieldOf("crew_away", CrewAway.EMPTY).forGetter(AwayLedger::crew),
            logged("seats_away", SeatsAway.CODEC, SeatsAway.EMPTY).optionalFieldOf("seats_away", SeatsAway.EMPTY).forGetter(AwayLedger::seats),
            logged("bodies_away", BodiesAway.CODEC, BodiesAway.EMPTY).optionalFieldOf("bodies_away", BodiesAway.EMPTY).forGetter(AwayLedger::bodies))
            .apply(instance, AwayLedger::new));

    /**
     * The section's codec, but one that cannot be read comes back as {@code empty} with an error in the log naming the section (as NeoForge
     * logged an attachment it could not read), instead of failing the whole ledger or being dropped without a word.
     */
    private static <S> Codec<S> logged(String name, Codec<S> codec, S empty) {
        return codec.mapResult(new Codec.ResultFunction<>() {
            @Override
            public <T> DataResult<Pair<S, T>> apply(DynamicOps<T> ops, T input, DataResult<Pair<S, T>> read) {
                if (read.isSuccess()) {
                    return read;
                }
                VoidReclaimer.LOGGER.error("The away ledger's {} section could not be read and is left empty: {}", name,
                        read.error().map(DataResult.Error::message).orElse("?"));
                return DataResult.success(Pair.of(empty, input));
            }

            @Override
            public <T> DataResult<T> coApply(DynamicOps<T> ops, S input, DataResult<T> written) {
                return written;
            }
        });
    }

    public AwayLedger withCores(CoresGone now) {
        return now == cores ? this : new AwayLedger(now, crew, seats, bodies);
    }

    public AwayLedger withCrew(CrewAway now) {
        return now == crew ? this : new AwayLedger(cores, now, seats, bodies);
    }

    public AwayLedger withSeats(SeatsAway now) {
        return now == seats ? this : new AwayLedger(cores, crew, now, bodies);
    }

    public AwayLedger withBodies(BodiesAway now) {
        return now == bodies ? this : new AwayLedger(cores, crew, seats, now);
    }

    /**
     * This ledger with the lines of the old attachments added. A player with a line in both keeps this ledger's (the newer); places of
     * gone cores are added, each once.
     */
    public AwayLedger merged(CoresGone oldCores, CrewAway oldCrew, SeatsAway oldSeats) {
        CoresGone nextCores = cores;
        for (var entry : oldCores.gone().entrySet()) {
            for (GlobalPos place : entry.getValue()) {
                nextCores = nextCores.plus(entry.getKey(), place);
            }
        }
        CrewAway nextCrew = crew;
        for (var entry : oldCrew.aboard().entrySet()) {
            if (nextCrew.of(entry.getKey()).isEmpty()) {
                nextCrew = nextCrew.with(entry.getKey(), entry.getValue());
            }
        }
        SeatsAway nextSeats = seats;
        for (var entry : oldSeats.away().entrySet()) {
            if (nextSeats.of(entry.getKey()).isEmpty()) {
                nextSeats = nextSeats.with(entry.getKey(), entry.getValue());
            }
        }
        return withCores(nextCores).withCrew(nextCrew).withSeats(nextSeats);
    }

    /** The server's ledger, with any lines left in the old attachments moved in first. */
    public static AwayLedger of(MinecraftServer server) {
        ServerLevel ledger = server.overworld();
        moveOld(ledger);
        return ledger.getData(ModAttachments.AWAY_LEDGER);
    }

    /** Saves {@code now} as the server's ledger (nothing is written when it is the ledger already). */
    public static void set(MinecraftServer server, AwayLedger now) {
        ServerLevel ledger = server.overworld();
        if (now != ledger.getData(ModAttachments.AWAY_LEDGER)) {
            ledger.setData(ModAttachments.AWAY_LEDGER, now);
        }
    }

    public static CoresGone cores(MinecraftServer server) {
        return of(server).cores();
    }

    public static CrewAway crew(MinecraftServer server) {
        return of(server).crew();
    }

    public static SeatsAway seats(MinecraftServer server) {
        return of(server).seats();
    }

    public static BodiesAway bodies(MinecraftServer server) {
        return of(server).bodies();
    }

    public static void setCores(MinecraftServer server, CoresGone now) {
        set(server, of(server).withCores(now));
    }

    public static void setCrew(MinecraftServer server, CrewAway now) {
        set(server, of(server).withCrew(now));
    }

    public static void setSeats(MinecraftServer server, SeatsAway now) {
        set(server, of(server).withSeats(now));
    }

    public static void setBodies(MinecraftServer server, BodiesAway now) {
        set(server, of(server).withBodies(now));
    }

    /**
     * Moves whatever the old attachments hold (a world saved before the one ledger) into it, and removes them. Whether anything was moved.
     */
    public static boolean moveOld(ServerLevel ledger) {
        boolean cores = ledger.hasData(ModAttachments.CORES_GONE);
        boolean crew = ledger.hasData(ModAttachments.CREW_AWAY);
        boolean seats = ledger.hasData(ModAttachments.SEATS_AWAY);
        if (!cores && !crew && !seats) {
            return false;
        }
        AwayLedger was = ledger.getData(ModAttachments.AWAY_LEDGER);
        AwayLedger now = was.merged(
                cores ? ledger.getData(ModAttachments.CORES_GONE) : CoresGone.EMPTY,
                crew ? ledger.getData(ModAttachments.CREW_AWAY) : CrewAway.EMPTY,
                seats ? ledger.getData(ModAttachments.SEATS_AWAY) : SeatsAway.EMPTY);
        ledger.setData(ModAttachments.AWAY_LEDGER, now);
        ledger.removeData(ModAttachments.CORES_GONE);
        ledger.removeData(ModAttachments.CREW_AWAY);
        ledger.removeData(ModAttachments.SEATS_AWAY);
        VoidReclaimer.LOGGER.info("Moved the away lines of an older save into the one away ledger");
        return true;
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        moveOld(event.getServer().overworld());
    }
}
