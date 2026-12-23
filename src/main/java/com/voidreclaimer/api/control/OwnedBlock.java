package com.voidreclaimer.api.control;

import java.util.Optional;
import java.util.UUID;

/**
 * A block entity that belongs to one player: the Fabricator, the Charging Pad and the Jump Drive implement it, and an addon's block entity
 * may. A Lifter carries it off for nobody else.
 */
public interface OwnedBlock {
    /** The player it belongs to, or empty when it is anybody's. Asked on the server. */
    Optional<UUID> owner();
}
