package com.voidreclaimer.api.event;

import com.voidreclaimer.api.body.BodyParts;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * Fired on the game bus (server side) after a body changed: a section or module installed or removed, a new look. {@link BodyParts} shows
 * the sections and modules but not the look, so a change of look alone fires this with a previous and a current that read the same.
 */
public class BodyChangedEvent extends LivingEvent {
    private final BodyParts previous;
    private final BodyParts current;

    public BodyChangedEvent(LivingEntity entity, BodyParts previous, BodyParts current) {
        super(entity);
        this.previous = previous;
        this.current = current;
    }

    /** What the body had installed before the change. */
    public BodyParts getPrevious() {
        return previous;
    }

    /** What the body has installed now. */
    public BodyParts getCurrent() {
        return current;
    }
}
