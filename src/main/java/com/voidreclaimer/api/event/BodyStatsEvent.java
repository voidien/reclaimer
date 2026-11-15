package com.voidreclaimer.api.event;

import com.voidreclaimer.api.body.BodyParts;
import com.voidreclaimer.api.body.BodyStats;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * Fired on the game bus on both sides when a body's stats are computed: after any change to the body, and once per
 * session. Replace the stats to change them; the result is cached until the body changes.
 */
public class BodyStatsEvent extends LivingEvent {
    private final BodyParts body;
    private BodyStats stats;

    public BodyStatsEvent(LivingEntity entity, BodyParts body, BodyStats stats) {
        super(entity);
        this.body = body;
        this.stats = stats;
    }

    /** What the body has installed, which the stats are computed from. */
    public BodyParts getBody() {
        return body;
    }

    public BodyStats getStats() {
        return stats;
    }

    public void setStats(BodyStats stats) {
        this.stats = stats;
    }
}
