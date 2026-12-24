package com.voidreclaimer.ship;

import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.network.CrewControlsPayload;
import com.voidreclaimer.network.HelmReadoutPayload;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Who has the controls of one Helm's vessel, on the server (multi-seat bridges): it reads the seats, asks {@link Controls} what a press of
 * the controls key does, and does it. Which seat flies is kept on the seats ({@link HelmSeat#flies}, {@link HelmSeat#letGo}), which go
 * with their vessel through a dock, a portal and a jump while a Helm's block is made anew; only the ask is kept here, and it ends with the
 * block. Nothing is saved. A vessel with no Crew Station never comes here but for looks that change nothing.
 */
public final class CrewControls {
    /** The key that hands the controls about, as the player has it bound. */
    public static final String KEY = "key.void_reclaimer.controls";
    /** The one flying reads an ask anew this often, in ticks: a line stays three seconds, and another may take its place. */
    private static final int ASK_AGAIN = 40;

    private final HelmBlockEntity helm;
    @Nullable
    private Controls.Ask ask;
    /** The tick whoever flies came to it by a press. */
    private long since = -Controls.SETTLE_TICKS;
    private long asked;
    /** Who flew from a Crew Station at the last tick: when they are gone, the Helm's sitter is told they fly. */
    @Nullable
    private UUID crewFlew;
    private final Told told = new Told();

    CrewControls(HelmBlockEntity helm) {
        this.helm = helm;
    }

    /** What one sitter was last told of the controls: sent when it changes, and every few ticks, since a client hears of its seat later than of this. */
    static final class Told {
        private static final int AGAIN = 10;
        @Nullable
        private UUID who;
        @Nullable
        private CrewControlsPayload last;

        void tell(ServerPlayer player, CrewControlsPayload now, long gameTime) {
            if (!player.getUUID().equals(who) || !now.equals(last) || gameTime % AGAIN == 0) {
                who = player.getUUID();
                last = now;
                PacketDistributor.sendToPlayer(player, now);
            }
        }

        void forget() {
            who = null;
            last = null;
        }
    }

    /** The Helm of the chair {@code player} sits in: that Helm, or the one a Crew Station works with. Null in no chair, or with no Helm. Server only. */
    @Nullable
    public static HelmBlockEntity helmOf(Player player) {
        if (!(player.getVehicle() instanceof HelmSeat seat) || !(player.level() instanceof ServerLevel server)) {
            return null;
        }
        return switch (server.getBlockEntity(seat.helmPos())) {
            case HelmBlockEntity helm -> helm;
            case CrewStationBlockEntity station -> station.helm();
            case null, default -> null;
        };
    }

    /** The Helm {@code player} flies by, from its own chair or from a Crew Station, or null when they do not fly. */
    @Nullable
    public static HelmBlockEntity flownBy(Player player) {
        HelmBlockEntity helm = helmOf(player);
        Player pilot = helm == null ? null : helm.pilot();
        return pilot != null && pilot.getUUID().equals(player.getUUID()) ? helm : null;
    }

    /** Whether {@code player} flies a vessel: its Helm's keys are theirs. */
    public static boolean fliesNow(Player player) {
        return flownBy(player) != null;
    }

    /**
     * Whether {@code player} sits in a vessel's chair and does not fly: their keys are not the vessel's. A seat whose vessel is not loaded
     * yet (a login) refuses nothing, as it never has.
     */
    public static boolean refuses(Player player) {
        return player.getVehicle() instanceof HelmSeat seat && player.level() instanceof ServerLevel server
                && server.getBlockEntity(seat.helmPos()) instanceof ShipChair && flownBy(player) == null;
    }

    /** Tells {@code player}, whose flight key did nothing because they do not fly, who does. */
    public static void tellRefused(ServerPlayer player) {
        HelmBlockEntity helm = helmOf(player);
        if (helm == null) {
            say(player, ChatFormatting.GRAY, "no_helm");
            return;
        }
        Player pilot = helm.pilot();
        if (pilot == null) {
            say(player, ChatFormatting.YELLOW, "nobody_flies", Component.keybind(KEY));
        } else {
            say(player, ChatFormatting.YELLOW, "other_flies", name(pilot), Component.keybind(KEY));
        }
    }

    /** {@code player} pressed the controls key. */
    public static void key(ServerPlayer player) {
        if (!(player.getVehicle() instanceof HelmSeat seat) || !(player.serverLevel().getBlockEntity(seat.helmPos()) instanceof ShipChair)) {
            return;
        }
        HelmBlockEntity helm = helmOf(player);
        if (helm == null) {
            say(player, ChatFormatting.GRAY, "no_helm");
            return;
        }
        helm.controls().press(player, player.serverLevel());
    }

    private Controls.Seats seats(ServerLevel server) {
        Player sitter = helm.sitter();
        HelmSeat chair = sitter == null ? null : HelmSeats.of(server, helm.getBlockPos());
        Player crew = HelmSeats.flying(server, helm.getBlockPos());
        return new Controls.Seats(sitter == null ? null : sitter.getUUID(), chair != null && chair.letGo(), crew == null ? null : crew.getUUID());
    }

    private void press(ServerPlayer player, ServerLevel server) {
        ServerSubLevel ship = Ships.shipAt(server, helm.getBlockPos());
        if (ship == null) {
            return;
        }
        long now = server.getGameTime();
        Controls.Seats before = seats(server);
        boolean stations = Ships.entitiesOf(server, ship).stream().anyMatch(CrewStationBlockEntity.class::isInstance);
        Controls.Press press = Controls.press(player.getUUID(), stations, before, standing(server), now, since);
        settle(server, before, press, now);
        ServerPlayer other = press.other() == null ? null : server.getServer().getPlayerList().getPlayer(press.other());
        Component key = Component.keybind(KEY);
        switch (press.did()) {
            case TOOK -> say(player, ChatFormatting.AQUA, "took", key);
            case ASKED -> {
                say(player, ChatFormatting.AQUA, "asked", name(other));
                tellAsked(server, now);
            }
            case ANOTHER_ASKS -> say(player, ChatFormatting.YELLOW, "another_asks", name(other));
            case HANDED -> {
                say(player, ChatFormatting.AQUA, "handed", name(other));
                say(other, ChatFormatting.AQUA, "yours_from", name(player), key);
            }
            case GAVE_BACK -> {
                say(player, ChatFormatting.AQUA, "handed", name(other));
                say(other, ChatFormatting.AQUA, "yours_from", name(player), key);
            }
            case LET_GO -> say(player, ChatFormatting.YELLOW, "let_go", key);
            case NOTHING -> { }
        }
    }

    /** Makes what {@code press} says so: the ask, the seats, and since when whoever flies now does. */
    private void settle(ServerLevel server, Controls.Seats before, Controls.Press press, long now) {
        ask = press.ask();
        if (!Controls.sameFlier(before, press.seats())) {
            since = now;
        }
        set(server, before, press.seats());
        crewFlew = press.seats().crew();
    }

    /** Why {@link #give} gave nothing: the Helm is on no vessel, nobody of that name sits in this Helm's chairs, or they fly already. */
    public static final String NO_VESSEL = "no_vessel", NOT_SEATED = "not_seated", ALREADY_FLIES = "already_flies";

    /**
     * Gives the controls to the player named {@code name} (in any case, as commands take names), who sits in this Helm or at a Crew Station that
     * works with it, whoever flies now; both are told. For a computer. Null when done, else why not. Server thread.
     */
    @Nullable
    public String give(String name) {
        if (!(helm.getLevel() instanceof ServerLevel server) || Ships.shipAt(server, helm.getBlockPos()) == null) {
            return NO_VESSEL;
        }
        Player to = java.util.stream.Stream.concat(java.util.stream.Stream.ofNullable(helm.sitter()), stations().map(CrewStationBlockEntity::sitter))
                .filter(one -> one.getGameProfile().getName().equalsIgnoreCase(name)).findFirst().orElse(null);
        if (!(to instanceof ServerPlayer player)) {
            return NOT_SEATED;
        }
        Controls.Seats before = seats(server);
        Controls.Press given = Controls.give(player.getUUID(), before, standing(server));
        if (given.did() == Controls.Did.NOTHING) {
            return ALREADY_FLIES;
        }
        settle(server, before, given, server.getGameTime());
        say(player, ChatFormatting.AQUA, "took", Component.keybind(KEY));
        say(given.other() == null ? null : server.getServer().getPlayerList().getPlayer(given.other()), ChatFormatting.AQUA, "handed", name(player));
        return null;
    }

    /** The Crew Stations with somebody in them that work with this Helm. */
    private java.util.stream.Stream<CrewStationBlockEntity> stations() {
        return helm.getLevel() instanceof ServerLevel server && Ships.shipAt(server, helm.getBlockPos()) instanceof ServerSubLevel ship
                ? Ships.entitiesOf(server, ship).stream().filter(CrewStationBlockEntity.class::isInstance).map(CrewStationBlockEntity.class::cast)
                        .filter(station -> station.sitter() != null && station.helm() == helm)
                : java.util.stream.Stream.empty();
    }

    /** The ask that stands: made by someone who still sits at this vessel's chairs. Null, and forgotten, otherwise. */
    @Nullable
    private Controls.Ask standing(ServerLevel server) {
        if (ask != null) {
            ServerPlayer asker = server.getServer().getPlayerList().getPlayer(ask.who());
            if (asker == null || !asker.isAlive() || asker.level() != server || helmOf(asker) != helm || server.getGameTime() > ask.until()) {
                ask = null;
            }
        }
        return ask;
    }

    /** Makes {@code after} so on the seats. Whoever stops or starts flying does so with no key held: a client sends its keys anew once told it flies. */
    private void set(ServerLevel server, Controls.Seats before, Controls.Seats after) {
        HelmSeat chair = HelmSeats.of(server, helm.getBlockPos());
        if (chair != null) {
            chair.setLetGo(after.letGo());
        }
        HelmSeats.noneFlies(server, helm.getBlockPos());
        if (after.crew() != null && server.getServer().getPlayerList().getPlayer(after.crew()) instanceof ServerPlayer crew
                && crew.getVehicle() instanceof HelmSeat seat) {
            seat.fly(helm.getBlockPos());
        }
        if (!Controls.sameFlier(before, after)) {
            letKeysGo(server, before.flier());
            letKeysGo(server, after.flier());
        }
    }

    private static void letKeysGo(ServerLevel server, @Nullable UUID who) {
        ServerPlayer player = who == null ? null : server.getServer().getPlayerList().getPlayer(who);
        if (player != null) {
            player.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE);
            player.setData(ModAttachments.PILOT_MOUSE, PilotMouse.NONE);
        }
    }

    /** Once a tick, after the Helm's own: the ask is read again by the one flying, and the Helm's sitter is told who has the controls when it is not simply them. */
    void tick(ServerLevel server) {
        long now = server.getGameTime();
        Player crew = HelmSeats.flying(server, helm.getBlockPos());
        Player pilot = helm.pilot();
        Player sitter = helm.sitter();
        if (crewFlew != null && crew == null && pilot instanceof ServerPlayer back) {
            // The one who flew from a Crew Station left it, was lost with it, logged out or died.
            say(back, ChatFormatting.AQUA, "yours", Component.keybind(KEY));
        }
        crewFlew = crew == null ? null : crew.getUUID();
        if (ask != null && standing(server) != null) {
            if (pilot == null || pilot.getUUID().equals(ask.who())) {
                ask = null;
            } else if (now - asked >= ASK_AGAIN && now <= ask.until() - Controls.ASK_GRACE - ASK_AGAIN) {
                tellAsked(server, now);
            }
        }
        if (sitter instanceof ServerPlayer seated && pilot != sitter) {
            // They read the vessel on, as anyone at a Crew Station does.
            PacketDistributor.sendToPlayer(seated, new HelmReadoutPayload(helm.readout()));
            told.tell(seated, view(helm.getBlockPos(), seated), now);
        } else {
            if (sitter instanceof ServerPlayer seated && seated.getUUID().equals(told.who)) {
                told.tell(seated, view(helm.getBlockPos(), seated), now);
            }
            told.forget();
        }
    }

    private void tellAsked(ServerLevel server, long now) {
        ServerPlayer asker = ask == null ? null : server.getServer().getPlayerList().getPlayer(ask.who());
        if (asker != null && helm.pilot() instanceof ServerPlayer pilot) {
            asked = now;
            say(pilot, ChatFormatting.GOLD, "asks", name(asker), Component.keybind(KEY));
        }
    }

    /**
     * One of the vessel's crew.
     *
     * @param name    their name
     * @param station whether they sit at a Crew Station, not in the Helm
     * @param flies   whether they fly
     */
    public record Member(String name, boolean station, boolean flies) {}

    /** Everyone in this Helm's vessel's chairs: whoever sits in the Helm first, then the Crew Stations that work with it, by name. */
    public java.util.List<Member> crew() {
        java.util.List<Member> out = new java.util.ArrayList<>();
        Player pilot = helm.pilot();
        Player sitter = helm.sitter();
        if (sitter != null) {
            out.add(new Member(sitter.getGameProfile().getName(), false, sitter == pilot));
        }
        stations().map(station -> new Member(station.sitter().getGameProfile().getName(), true, station.sitter() == pilot))
                .sorted(java.util.Comparator.comparing(Member::name)).forEach(out::add);
        return out;
    }

    /** Who has the controls, as the one in the chair at {@code chair} is told. */
    CrewControlsPayload view(BlockPos chair, Player viewer) {
        Player pilot = helm.pilot();
        HelmBlockEntity.Script script = pilot == null ? helm.script() : null;
        FlightSettings settings = pilot != null ? pilot.getData(ModAttachments.FLIGHT_SETTINGS) : null;
        boolean parked = helm.parkingHolds();
        return new CrewControlsPayload(chair, Optional.of(helm.getBlockPos()), pilot != null && pilot.getUUID().equals(viewer.getUUID()),
                pilot == null ? "" : pilot.getGameProfile().getName(), script != null,
                settings != null ? settings.dampener() : script != null ? script.dampener() : parked,
                settings != null ? settings.rcsLock() : script != null ? script.rcsLock() : parked);
    }

    private static Component name(@Nullable Player player) {
        return player == null ? Component.empty() : Component.literal(player.getGameProfile().getName());
    }

    private static void say(@Nullable ServerPlayer player, ChatFormatting colour, String key, Object... args) {
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.controls." + key, args).withStyle(colour), true);
        }
    }
}
