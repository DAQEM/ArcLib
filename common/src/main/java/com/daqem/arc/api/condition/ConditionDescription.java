package com.daqem.arc.api.condition;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Presentation data only. Callers own the returned icon stack. */
public record ConditionDescription(Component name, Component text, ItemStack icon) {
    private static final Map<IConditionType<?>, Function<ICondition, ConditionDescription>> DESCRIBERS =
            new ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    public static <T extends ICondition> void register(IConditionType<T> type, Function<T, ConditionDescription> describer) {
        DESCRIBERS.put(type, condition -> describer.apply((T) condition));
    }

    public static ConditionDescription describe(ICondition condition) {
        var describer = DESCRIBERS.get(condition.getType());
        if (describer != null) return describer.apply(condition);
        return new ConditionDescription(condition.getName(), condition.getDescription(), condition.getIcon());
    }
}
