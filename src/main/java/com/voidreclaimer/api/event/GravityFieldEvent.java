package com.voidreclaimer.api.event;

import com.voidreclaimer.api.gravity.GravitySource;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A gravity field is about to be made from its source (the owner's answer of 2026-11-11), on the game bus: a Gravity Generator's, a
 * Dense Core's or an addon's {@link GravitySource}'s. An addon can give the source another field with {@link #setMade}, a weaker one in
 * a storm or a wider one beside its own booster block, or cancel the event, and the source makes no field. Whatever is set is held to
 * a generator's limits, as a source's own numbers are (strength -1..1, radius and box sides 0..256).
 *
 * <p>Fields are made anew every tick they are asked for, so this fires once a tick for every source that makes a field, and nothing
 * stands from one tick to the next: answer the same way each time. It fires on the server only (gravity sync, 2026-11-19): a player's
 * client flies by the fields the server made and sent it ({@code space/GravitySync}), so the answer given here is what the player's
 * own body feels too, and a handler needs no client half. It must be cheap and must not change the world. A handler that throws is logged once and the source keeps its own
 * field. A big asteroid's natural gravity has no source and does not fire this.
 */
public final class GravityFieldEvent extends Event implements ICancellableEvent {
    private final Level level;
    private final BlockEntity source;
    @Nullable
    private final UUID ship;
    private GravitySource.Made made;

    public GravityFieldEvent(Level level, BlockEntity source, @Nullable UUID ship, GravitySource.Made made) {
        this.level = level;
        this.source = source;
        this.ship = ship;
        this.made = made;
    }

    /** The source's level, a server's. */
    public Level getLevel() {
        return level;
    }

    /** The block entity making the field; it is a {@link GravitySource}. */
    public BlockEntity getSource() {
        return source;
    }

    /** The ship the source is on, by Sable's id for it, or null for a source among the world's blocks. */
    @Nullable
    public UUID getShip() {
        return ship;
    }

    /** The field as it will be made: the source's own until a handler sets another. */
    public GravitySource.Made getMade() {
        return made;
    }

    /** Makes {@code made} instead; null is ignored (cancel the event for no field). */
    public void setMade(GravitySource.Made made) {
        if (made != null) {
            this.made = made;
        }
    }
}
