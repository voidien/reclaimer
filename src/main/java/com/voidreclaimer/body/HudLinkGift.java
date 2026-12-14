package com.voidreclaimer.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A player's free HUD Link for a world from before it (docs/design/ui.md, "HUD Link", "Old worlds and a switch"), saved per player
 * ({@code ModAttachments.HUD_LINK_GIFT}, kept on death). {@code looked}: the first login on a build with the HUD Link has looked at the
 * player, so it never looks again; {@code owed}: a Link is due and waits for room in the inventory ({@link HudLinkGifts}).
 *
 * <p>A player with no saved value is one who has not logged in since the HUD Link came: a new world's player is looked at on the first
 * login, before First Dust, and never gets one; an old world's player past First Dust gets one at the first login after the update.
 */
public record HudLinkGift(boolean looked, boolean owed) {
    /** Not looked at yet: every player saved before this build, and every new one. */
    public static final HudLinkGift NOT_LOOKED = new HudLinkGift(false, false);
    /** Looked at, nothing due. */
    public static final HudLinkGift DONE = new HudLinkGift(true, false);
    /** Looked at, one Link due. */
    public static final HudLinkGift OWED = new HudLinkGift(true, true);

    public static final Codec<HudLinkGift> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("looked", false).forGetter(HudLinkGift::looked),
            Codec.BOOL.optionalFieldOf("owed", false).forGetter(HudLinkGift::owed)
    ).apply(instance, HudLinkGift::new));

    /**
     * What a login makes of this. Looked at already: unchanged. {@code gateOn} false ({@code hud.needsLink} off: nothing needs a Link):
     * unchanged too, so a world that turns the gate on later still gives its old players theirs. {@code away} (the player's mind is in a
     * remote shell, its own body saved elsewhere, so whether it carries a Link can't be read): unchanged, looked at next time. Else
     * looked at, and a Link owed when the player is past First Dust and owns none.
     */
    public HudLinkGift atLogin(boolean gateOn, boolean away, boolean pastFirstDust, boolean ownsLink) {
        if (looked || !gateOn || away) {
            return this;
        }
        return pastFirstDust && !ownsLink ? OWED : DONE;
    }

    /** This with the owed Link handed over. */
    public HudLinkGift given() {
        return owed ? DONE : this;
    }
}
