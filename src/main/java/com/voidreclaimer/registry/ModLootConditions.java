package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's loot conditions. */
public final class ModLootConditions {
    public static final DeferredRegister<LootItemConditionType> CONDITIONS = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, VoidReclaimer.MOD_ID);

    /** {@link KeepsUnreadCondition}: the block entity being broken keeps a stack it can't read. */
    public static final Supplier<LootItemConditionType> KEEPS_UNREAD = CONDITIONS.register("keeps_unread", () -> new LootItemConditionType(KeepsUnreadCondition.CODEC));

    private ModLootConditions() {}
}
