package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A Helm's pilot, whoever flies its vessel, has changed, on the game bus and the server side: {@link Seated} when a player takes the chair,
 * or the controls from a Crew Station aboard, {@link Left} when the one who flew flies no more: handed the controls over, let go of them, got up, was thrown out, died, or left a shared server. A Helm broken or taken away under its pilot
 * is a {@code Left} too, told by the seat, with the ship the Helm was on. One pilot giving way to another in the same tick is a
 * {@code Left}, then a {@code Seated}.
 *
 * <p>Not told: a player who quits a world seated and comes back seated (the game puts them back in the chair before the Helm looks);
 * a Helm replaced by another in the same place within a tick, which tells {@code Seated} again with no {@code Left}; and a copy of a
 * Helm (a schematic, {@code /clone}) carries whom the first one told of, and tells of them as gone.
 *
 * <p>Listen to {@link Seated} and {@link Left} each by its own class: the bus refuses a listener for this abstract class.
 *
 * <p>Posted from the Helm's own tick, so within a tick of the change. Told only, nothing to change: to keep a player out of the chair,
 * cancel the interaction that seats them. A pilot who stays seated while the vessel docks or is let go is not told of again.
 */
public abstract class HelmPilotEvent extends Event {
    private final ServerLevel level;
    private final BlockPos helm;
    @Nullable
    private final UUID ship;
    private final UUID pilot;
    private final String pilotName;

    protected HelmPilotEvent(ServerLevel level, BlockPos helm, @Nullable UUID ship, UUID pilot, String pilotName) {
        this.level = level;
        this.helm = helm.immutable();
        this.ship = ship;
        this.pilot = pilot;
        this.pilotName = pilotName;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The Helm's block: in its ship's plot when it is built into one. */
    public BlockPos getHelm() {
        return helm;
    }

    /** The ship the Helm is built into, by Sable's id for it (a station's while docked), or null for a Helm on no ship. */
    @Nullable
    public UUID getShip() {
        return ship;
    }

    /** The player's id. For {@link Left} they may no longer be in the level, or on the server. */
    public UUID getPilot() {
        return pilot;
    }

    /** The player's name, as their profile has it. */
    public String getPilotName() {
        return pilotName;
    }

    /** A player has taken the Helm's chair: from now the Helm flies by their keys, and a script's input is ignored. */
    public static final class Seated extends HelmPilotEvent {
        public Seated(ServerLevel level, BlockPos helm, @Nullable UUID ship, UUID pilot, String pilotName) {
            super(level, helm, ship, pilot, pilotName);
        }
    }

    /** The player who sat at the Helm is gone from its chair: the Helm is empty, parked, or its script's again. */
    public static final class Left extends HelmPilotEvent {
        public Left(ServerLevel level, BlockPos helm, @Nullable UUID ship, UUID pilot, String pilotName) {
            super(level, helm, ship, pilot, pilotName);
        }
    }
}
