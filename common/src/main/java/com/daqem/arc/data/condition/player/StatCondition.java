package com.daqem.arc.data.condition.player;

import com.daqem.arc.api.ComparisonType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.api.definition.*;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.math.ConstantNumberProvider;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;

import static com.daqem.arc.api.definition.ArcField.Type.*;

public final class StatCondition extends AbstractCondition {
    private final Identifier category, id;
    private final Stat<?> stat;
    private final ComparisonType comparison;
    private final INumberProvider value;

    public StatCondition(boolean inverted, Identifier category, Identifier id, ComparisonType comparison, INumberProvider value) {
        super(inverted);
        this.category = category;
        this.id = id;
        this.comparison = comparison;
        this.value = value;
        stat = resolve(BuiltInRegistries.STAT_TYPE.getOptional(category)
                .orElseThrow(() -> new JsonParseException("Unknown stat type " + category)), id);
    }

    private static <T> Stat<T> resolve(StatType<T> type, Identifier id) {
        return type.get(type.getRegistry().getOptional(id)
                .orElseThrow(() -> new JsonParseException("Unknown stat " + id)));
    }

    @Override public IConditionType<?> getType() { return IConditionType.STAT; }
    @Override public Component getDescription() {
        return getDescription(category.toString(), id.toString(), comparison.getSymbol(), value.getDescription());
    }

    @Override public boolean isMet(ActionData data) {
        return data.getPlayer() instanceof ServerPlayer player
                && comparison.compare(player.getStats().getValue(stat), value.resolve(data));
    }

    public static final class Serializer implements FieldSerializer.Condition<StatCondition> {
        @Override public void define(ArcFields<StatCondition> fields) {
            fields.field("stat_type", IDENTIFIER, c -> c.category).picker("stat_type", false).optional("minecraft:custom");
            fields.field("stat", IDENTIFIER, c -> c.id);
            fields.field("value", NUMBER_PROVIDER, c -> c.value).optional(1);
            fields.field("comparison", ENUM, c -> c.comparison).choices(ComparisonType.class).optional(">=");
        }

        @Override public StatCondition fromJson(Identifier location, JsonObject json, boolean inverted) {
            return new StatCondition(inverted, getIdentifier(json, "stat_type", Identifier.parse("minecraft:custom")),
                    getIdentifier(json, "stat"), getComparisonType(json, "comparison", ComparisonType.GREATER_THAN_OR_EQUAL),
                    getNumberProvider(json, "value", new ConstantNumberProvider(1)));
        }
    }
}
