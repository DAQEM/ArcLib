package com.daqem.arc.data.condition.advancement;

import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.api.definition.*;
import com.daqem.arc.data.ActionData;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class HasAdvancementCondition extends AbstractCondition {
    private final Identifier id;

    public HasAdvancementCondition(boolean inverted, Identifier id) {
        super(inverted);
        this.id = id;
    }

    @Override public IConditionType<?> getType() { return IConditionType.HAS_ADVANCEMENT; }
    @Override public Component getDescription() { return getDescription(id.toString()); }
    @Override public ItemStack getIcon() { return Items.BOOK.getDefaultInstance(); }

    @Override
    public boolean isMet(ActionData data) {
        if (!(data.getPlayer() instanceof ServerPlayer player)) return false;
        var advancement = player.level().getServer().getAdvancements().get(id);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    public static final class Serializer implements FieldSerializer.Condition<HasAdvancementCondition> {
        @Override public void define(ArcFields<HasAdvancementCondition> fields) {
            fields.field("id", ArcField.Type.IDENTIFIER, c -> c.id).picker("advancement", false);
        }

        @Override public HasAdvancementCondition fromJson(Identifier location, JsonObject json, boolean inverted) {
            return new HasAdvancementCondition(inverted, getIdentifier(json, "id"));
        }
    }
}
